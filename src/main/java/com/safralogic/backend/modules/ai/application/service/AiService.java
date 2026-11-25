package com.safralogic.backend.modules.ai.application.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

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

    private final AttachmentReader attachmentReader;
    private final FlowStateService flowStateService;
    private final IntentClassifier intentClassifier;
    private final Map<RouteDecision, Specialist> specialists;
    private final RefusalHandback refusalHandback;

    public AiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier intentClassifier, List<Specialist> specialists, RefusalHandback refusalHandback) {
        this.attachmentReader = attachmentReader;
        this.flowStateService = flowStateService;
        this.intentClassifier = intentClassifier;
        this.specialists = indexByRoute(specialists);
        this.refusalHandback = refusalHandback;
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
        Flux<String> reply = fileBase64 != null && !fileBase64.isEmpty()
                ? attachmentReader.read(fileBase64, mimeType)
                        .onErrorResume(e -> Flux.just(UserFacingError.of("Erro ao processar o anexo", e)))
                : classifyAndRoute(message, userId);
        return reply.map(AiService::withoutEmoji).concatWith(Flux.just(DONE));
    }

    /** O texto do assistente sai sem emoji; os eventos (cartões, ferramentas) passam como vieram. */
    private static String withoutEmoji(String chunk) {
        // Um "🔍{"event":...}" do modelo passa pelo ModelText (não começa como evento) e, sem o emoji, começaria.
        return ChatEvents.isEvent(chunk) ? chunk : ChatEvents.asText(EmojiStripper.strip(chunk));
    }

    private Flux<String> classifyAndRoute(String message, String userId) {
        FlowState currentFlow = flowStateService.getFlow(userId);
        return Flux.concat(
                Flux.just("{\"event\":\"thinking\"}"),
                intentClassifier.classify(message, currentFlow, FlowState.NONE, null)
                        // Sem o texto da mensagem: ela pode trazer CPF/CNPJ do cadastro de produtor.
                        // INFO: a rota é decisão de negócio e explica a resposta que a pessoa recebeu.
                        .doOnNext(decision -> log.info("AI router: flow={} decision={}", currentFlow, decision))
                        .flatMapMany(decision -> answer(decision, message, userId,
                                () -> handOff(decision, message, userId))));
    }

    /**
     * O especialista escolhido disse que o pedido não é dele: o fluxo preso nele acaba e o classificador decide de
     * novo, sem poder voltar para quem recusou (se insistir, vai ao assistente geral). Um repasse só; se o
     * segundo também recusar, responde o assistente geral, e ele nunca é chamado duas vezes na mesma mensagem.
     */
    private Flux<String> handOff(RouteDecision refused, String message, String userId) {
        flowStateService.clearFlow(userId);
        return intentClassifier.classify(message, FlowState.NONE, FlowState.NONE, refused)
                .map(next -> next == refused ? RouteDecision.SIMPLE_AGRO : next)
                .doOnNext(next -> log.info("AI handback: from={} to={}", refused, next))
                .flatMapMany(next -> next == refused
                        ? Flux.just(NOBODY_ANSWERS)
                        : answer(next, message, userId, () -> lastResort(next, message, userId)));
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
