package com.safralogic.backend.modules.ai.application.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Orquestra o chat: anexo vai direto ao leitor; texto passa pelo classificador e segue para o especialista da
 * rota. A aplicação só fala com portas; quem usa o modelo são os adaptadores.
 */
@Slf4j
@Service
public class AiService {

    private static final String DONE = "{\"event\":\"done\"}";

    /** Quando até o assistente geral recusa (só acontece se a mensagem o induzir a isso). */
    static final String NOBODY_ANSWERS = "Não consegui atender esse pedido. Pode dizer de outro jeito?";

    /** A tarefa em espera some depois de 30 minutos; o botão ou o pedido de retomar chegou tarde. */
    static final String EXPIRED = "Essa tarefa expirou. Me diga de novo o que quer fazer.";

    static final String DISCARDED = "Tarefa descartada.";

    private final AttachmentReader attachmentReader;
    private final FlowStateService flowStateService;
    private final IntentClassifier intentClassifier;
    private final Map<RouteDecision, Specialist> specialists;
    private final RefusalHandback refusalHandback;
    private final SuspendedTaskService suspendedTaskService;
    private final Map<FlowState, Specialist> specialistByFlow;

    public AiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier intentClassifier, List<Specialist> specialists, RefusalHandback refusalHandback,
            SuspendedTaskService suspendedTaskService) {
        this.attachmentReader = attachmentReader;
        this.flowStateService = flowStateService;
        this.intentClassifier = intentClassifier;
        this.specialists = indexByRoute(specialists);
        this.refusalHandback = refusalHandback;
        this.suspendedTaskService = suspendedTaskService;
        this.specialistByFlow = indexByFlow(specialists);
    }

    /** A rota de um fluxo sai do especialista que o abre; fluxo sem dono (como NONE) não tem rota. */
    private static Map<FlowState, Specialist> indexByFlow(List<Specialist> all) {
        Map<FlowState, Specialist> byFlow = new EnumMap<>(FlowState.class);
        for (Specialist specialist : all) {
            byFlow.putIfAbsent(specialist.flow(), specialist);
        }
        return byFlow;
    }

    /** Falha na subida se duas implementações disputam a mesma rota ou se falta o assistente geral. */
    private static Map<RouteDecision, Specialist> indexByRoute(List<Specialist> all) {
        Map<RouteDecision, Specialist> byRoute = new EnumMap<>(RouteDecision.class);
        for (Specialist specialist : all) {
            Specialist previous = byRoute.put(specialist.route(), specialist);
            if (previous != null) {
                throw new IllegalStateException("Dois especialistas atendem a rota " + specialist.route() + ": "
                        + previous.getClass().getName() + " e " + specialist.getClass().getName());
            }
        }
        if (!byRoute.containsKey(RouteDecision.SIMPLE_AGRO)) {
            throw new IllegalStateException(
                    "Falta o especialista da rota " + RouteDecision.SIMPLE_AGRO + ", que atende o que ninguém reivindica");
        }
        return byRoute;
    }

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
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
        return finish(withNotice(resumeTask(userId, null), userId));
    }

    /** O botão "Descartar": esquece a tarefa em espera. */
    public Flux<String> discard(String userId) {
        return finish(Flux.defer(() -> {
            suspendedTaskService.discard(userId);
            return Flux.just(DISCARDED);
        }));
    }

    private static Flux<String> finish(Flux<String> reply) {
        return reply.map(AiService::withoutEmoji).concatWith(Flux.just(DONE));
    }

    /** Se a troca de assunto deixou uma tarefa em espera, o cartão dela fecha a resposta de texto. */
    private Flux<String> withNotice(Flux<String> reply, String userId) {
        return reply.concatWith(suspendedTaskService.notice(userId));
    }

    /** O texto do assistente sai sem emoji; os eventos (cartões, ferramentas) passam como vieram. */
    private static String withoutEmoji(String chunk) {
        // Um "🔍{"event":...}" do modelo passa pelo ModelText (não começa como evento) e, sem o emoji, começaria.
        return ChatEvents.isEvent(chunk) ? chunk : ChatEvents.asText(EmojiStripper.strip(chunk));
    }

    private Flux<String> classifyAndRoute(String message, String userId) {
        FlowState currentFlow = flowStateService.getFlow(userId);
        FlowState suspendedFlow = suspendedFlow(userId);
        return Flux.concat(
                Flux.just("{\"event\":\"thinking\"}"),
                intentClassifier.classify(message, currentFlow, suspendedFlow, null)
                        .map(decision -> withoutOrphanResume(decision, suspendedFlow))
                        // Sem o texto da mensagem: ela pode trazer CPF/CNPJ do cadastro de produtor.
                        // INFO: a rota é decisão de negócio e explica a resposta que a pessoa recebeu.
                        .doOnNext(decision -> log.info("AI router: flow={} decision={}", currentFlow, decision))
                        .flatMapMany(decision -> decision == RouteDecision.RESUME
                                ? resumeTask(userId, message)
                                : suspendOnRouteChange(userId, currentFlow, decision)
                                        .thenMany(Flux.defer(() -> answer(decision, message, userId,
                                                () -> handOff(decision, message, userId, currentFlow))))));
    }

    /** RESUME sem tarefa em espera é engano do roteador: vai para o assistente geral, sem "expirou". */
    private static RouteDecision withoutOrphanResume(RouteDecision decision, FlowState suspendedFlow) {
        return decision == RouteDecision.RESUME && suspendedFlow == FlowState.NONE
                ? RouteDecision.SIMPLE_AGRO
                : decision;
    }

    private FlowState suspendedFlow(String userId) {
        return suspendedTaskService.peek(userId).map(SuspendedTask::flow).orElse(FlowState.NONE);
    }

    /** A pessoa foi para outro assunto: a coleta aberta fica em espera antes de o novo especialista responder. */
    private Mono<Void> suspendOnRouteChange(String userId, FlowState currentFlow, RouteDecision decision) {
        Specialist leaving = specialistByFlow.get(currentFlow);
        if (leaving == null || leaving.route() == decision) {
            return Mono.empty();
        }
        return suspendedTaskService.suspendIfPending(userId, currentFlow, leaving.route());
    }

    /**
     * Devolve a tarefa em espera ao especialista dela, com o pedido montado pelo servidor. Primeiro tira a tarefa
     * do cofre, depois guarda a coleta que a pessoa tinha aberta (a troca, mesmo que seja da mesma rota: a coleta
     * atual não pode se perder nem ser misturada com a retomada) e só então o especialista responde. Sem tarefa
     * (expirou, ou já foi retomada), avisa. {@code currentMessage} é o que a pessoa acabou de dizer na retomada
     * por texto (vai junto, para o dado não se perder); o botão não tem mensagem.
     */
    private Flux<String> resumeTask(String userId, String currentMessage) {
        return Flux.defer(() -> {
            Optional<SuspendedTask> taken = suspendedTaskService.take(userId);
            if (taken.isEmpty()) {
                return Flux.just(EXPIRED);
            }
            SuspendedTask task = taken.get();
            return suspendCurrentCollection(userId, flowStateService.getFlow(userId))
                    .thenMany(Flux.defer(() -> answer(task.route(),
                            SuspendedTaskService.resumeMessage(task, currentMessage), userId,
                            () -> Flux.just(NOBODY_ANSWERS))));
        });
    }

    /** Guarda a coleta aberta, seja qual for a rota dela; fluxo sem especialista dono (como NONE) não tem o que guardar. */
    private Mono<Void> suspendCurrentCollection(String userId, FlowState currentFlow) {
        Specialist leaving = specialistByFlow.get(currentFlow);
        return leaving == null ? Mono.empty() : suspendedTaskService.suspendIfPending(userId, currentFlow, leaving.route());
    }

    /**
     * O especialista escolhido disse que o pedido não é dele: o fluxo preso nele acaba e o classificador decide de
     * novo, sem poder voltar para quem recusou (se insistir, vai ao assistente geral). Um repasse só; se o
     * segundo também recusar, responde o assistente geral, e ele nunca é chamado duas vezes na mesma mensagem.
     */
    private Flux<String> handOff(RouteDecision refused, String message, String userId, FlowState startFlow) {
        return suspendIfStillInTheRefusedCollection(userId, startFlow, refused)
                .then(Mono.defer(() -> {
                    flowStateService.clearFlow(userId);
                    FlowState suspendedFlow = suspendedFlow(userId);
                    return intentClassifier.classify(message, FlowState.NONE, suspendedFlow, refused)
                            .map(next -> withoutOrphanResume(next, suspendedFlow));
                }))
                .map(next -> next == refused ? RouteDecision.SIMPLE_AGRO : next)
                .doOnNext(next -> log.info("AI handback: from={} to={}", refused, next))
                .flatMapMany(next -> next == RouteDecision.RESUME
                        ? resumeTask(userId, message)
                        : next == refused
                                ? Flux.just(NOBODY_ANSWERS)
                                : answer(next, message, userId, () -> lastResort(next, message, userId)));
    }

    /**
     * Só a coleta que estava aberta quando a mensagem chegou fica em espera: o especialista que acabou de entrar
     * e recusou não tem coleta própria, e a troca de rota já guardou a anterior (em {@link #suspendOnRouteChange}).
     */
    private Mono<Void> suspendIfStillInTheRefusedCollection(String userId, FlowState startFlow,
            RouteDecision refused) {
        Specialist leaving = specialistByFlow.get(startFlow);
        if (leaving == null || leaving.route() != refused) {
            return Mono.empty();
        }
        return suspendedTaskService.suspendIfPending(userId, startFlow, leaving.route());
    }

    private Flux<String> lastResort(RouteDecision refusedAgain, String message, String userId) {
        if (refusedAgain == RouteDecision.SIMPLE_AGRO) {
            return Flux.just(NOBODY_ANSWERS);
        }
        log.info("AI handback: from={} to={}", refusedAgain, RouteDecision.SIMPLE_AGRO);
        return answer(RouteDecision.SIMPLE_AGRO, message, userId, () -> Flux.just(NOBODY_ANSWERS));
    }

    /** Chama o especialista da rota, marca o fluxo dele e vigia a recusa na conversa onde ele guarda as trocas. */
    private Flux<String> answer(RouteDecision decision, String message, String userId,
            Supplier<Flux<String>> onRefusal) {
        Specialist specialist = specialists.getOrDefault(decision, specialists.get(RouteDecision.SIMPLE_AGRO));
        flowStateService.setFlow(userId, specialist.flow());
        return refusalHandback.guard(specialist.answer(message, userId), specialist.conversationId(userId),
                onRefusal);
    }
}
