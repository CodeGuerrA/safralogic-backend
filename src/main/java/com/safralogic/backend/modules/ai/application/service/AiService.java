package com.safralogic.backend.modules.ai.application.service;

import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;
import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Orquestra o chat: anexo vai direto ao leitor; texto passa pelo classificador e segue para o especialista da
 * rota. A tarefa em espera fica no {@link SuspendResumeCycle}; a escolha e a chamada do especialista, no
 * {@link SpecialistDispatcher}. A aplicação só fala com portas; quem usa o modelo são os adaptadores.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    private static final String DONE = "{\"event\":\"done\"}";

    static final String DISCARDED = "Tarefa descartada.";

    private final AttachmentReader attachmentReader;
    private final FlowStateService flowStateService;
    private final IntentClassifier intentClassifier;
    private final SpecialistDispatcher specialists;
    private final SuspendResumeCycle suspendResumeCycle;
    private final AiUserQuotaPort quota;

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        return withinQuota(userId, () -> answerMessage(message, fileBase64, mimeType, userId));
    }

    /**
     * O limite por pessoa vale antes de qualquer modelo (roteador, leitor de anexo ou especialista): a recusa sai
     * como os outros erros do chat, um texto e o "pronto", e não gasta nada.
     */
    private Flux<String> withinQuota(String userId, Supplier<Flux<String>> answer) {
        return Flux.defer(() -> quota.tryConsume(userId)
                ? answer.get()
                : finish(Flux.just("Você chegou ao limite de " + quota.messagesPerHour()
                        + " mensagens por hora no assistente. Tente de novo em alguns minutos.")));
    }

    private Flux<String> answerMessage(String message, String fileBase64, String mimeType, String userId) {
        // O anexo não toca na tarefa em espera (ler o cofre não suspende nada), mas o cartão precisa vir no fim:
        // o front encerra o cartão de retomar em qualquer resposta que não traga o aviso.
        Flux<String> reply = fileBase64 != null && !fileBase64.isEmpty()
                ? attachmentReader.read(fileBase64, mimeType)
                        .onErrorResume(e -> Flux.just(UserFacingError.of("Erro ao processar o anexo", e)))
                : classifyAndRoute(message, userId);
        return finish(withNotice(reply, userId));
    }

    /** O botão "Retomar": devolve a tarefa em espera ao especialista dela, ou diz que expirou. */
    public Flux<String> resume(String userId) {
        return withinQuota(userId, () -> finish(withNotice(suspendResumeCycle.resumeTask(userId, null), userId)));
    }

    /** O botão "Descartar": esquece a tarefa em espera. */
    public Flux<String> discard(String userId) {
        return finish(Flux.defer(() -> {
            suspendResumeCycle.discard(userId);
            return Flux.just(DISCARDED);
        }));
    }

    private static Flux<String> finish(Flux<String> reply) {
        return reply.map(AiService::withoutEmoji).concatWith(Flux.just(DONE));
    }

    /** Se a troca de assunto deixou uma tarefa em espera, o cartão dela fecha a resposta de texto. */
    private Flux<String> withNotice(Flux<String> reply, String userId) {
        return reply.concatWith(suspendResumeCycle.notice(userId));
    }

    /** O texto do assistente sai sem emoji; os eventos (cartões, ferramentas) passam como vieram. */
    private static String withoutEmoji(String chunk) {
        // Um "🔍{"event":...}" do modelo passa pelo ModelText (não começa como evento) e, sem o emoji, começaria.
        return ChatEvents.isEvent(chunk) ? chunk : ChatEvents.asText(EmojiStripper.strip(chunk));
    }

    private Flux<String> classifyAndRoute(String message, String userId) {
        FlowState currentFlow = flowStateService.getFlow(userId);
        FlowState suspendedFlow = suspendResumeCycle.suspendedFlow(userId);
        return Flux.concat(
                Flux.just("{\"event\":\"thinking\"}"),
                intentClassifier.classify(message, currentFlow, suspendedFlow, null)
                        // Sem o texto da mensagem: ela pode trazer CPF/CNPJ do cadastro de produtor.
                        // INFO: a rota é decisão de negócio e explica a resposta que a pessoa recebeu.
                        .doOnNext(decision -> log.info("AI router: flow={} decision={}", currentFlow, decision))
                        .flatMapMany(decision -> decision == RouteDecision.RESUME
                                ? suspendResumeCycle.resumeTask(userId, message)
                                : suspendResumeCycle.suspendOnRouteChange(userId, currentFlow, decision)
                                        .thenMany(suspendResumeCycle.answerRouted(userId, currentFlow, decision,
                                                message, () -> handOff(decision, message, userId, currentFlow)))));
    }

    /**
     * O especialista escolhido disse que o pedido não é dele: o fluxo preso nele acaba e o classificador decide de
     * novo, sem poder voltar para quem recusou (se insistir, vai ao assistente geral). Um repasse só; se o
     * segundo também recusar, responde o assistente geral, e ele nunca é chamado duas vezes na mesma mensagem.
     */
    private Flux<String> handOff(RouteDecision refused, String message, String userId, FlowState startFlow) {
        return suspendResumeCycle.suspendIfStillInTheRefusedCollection(userId, startFlow, refused)
                .then(Mono.defer(() -> {
                    flowStateService.clearFlow(userId);
                    return intentClassifier.classify(message, FlowState.NONE, suspendResumeCycle.suspendedFlow(userId),
                            refused);
                }))
                .map(next -> next == refused ? RouteDecision.SIMPLE_AGRO : next)
                .doOnNext(next -> log.info("AI handback: from={} to={}", refused, next))
                .flatMapMany(next -> next == RouteDecision.RESUME
                        ? suspendResumeCycle.resumeTask(userId, message)
                        : next == refused
                                ? Flux.just(SpecialistDispatcher.NOBODY_ANSWERS)
                                : suspendResumeCycle.answerRouted(userId, FlowState.NONE, next, message,
                                        () -> lastResort(next, message, userId)));
    }

    private Flux<String> lastResort(RouteDecision refusedAgain, String message, String userId) {
        if (refusedAgain == RouteDecision.SIMPLE_AGRO) {
            return Flux.just(SpecialistDispatcher.NOBODY_ANSWERS);
        }
        log.info("AI handback: from={} to={}", refusedAgain, RouteDecision.SIMPLE_AGRO);
        return specialists.answer(RouteDecision.SIMPLE_AGRO, message, userId,
                () -> Flux.just(SpecialistDispatcher.NOBODY_ANSWERS));
    }
}
