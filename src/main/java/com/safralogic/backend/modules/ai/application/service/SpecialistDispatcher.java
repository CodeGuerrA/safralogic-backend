package com.safralogic.backend.modules.ai.application.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;

/**
 * Acha o especialista de uma rota (ou o dono de um fluxo) e o chama: marca o fluxo dele e vigia a recusa na
 * conversa onde ele guarda as trocas. A aplicação só fala com a porta {@link Specialist}.
 */
@Service
public class SpecialistDispatcher {

    /** Quando até o assistente geral recusa (só acontece se a mensagem o induzir a isso). */
    static final String NOBODY_ANSWERS = "Não consegui atender esse pedido. Pode dizer de outro jeito?";

    private final Map<RouteDecision, Specialist> byRoute;
    private final Map<FlowState, Specialist> byFlow;
    private final FlowStateService flowStateService;
    private final RefusalHandback refusalHandback;
    private final ConversationNotes conversationNotes;

    public SpecialistDispatcher(List<Specialist> specialists, FlowStateService flowStateService,
            RefusalHandback refusalHandback, ConversationNotes conversationNotes) {
        this.byRoute = indexByRoute(specialists);
        this.byFlow = indexByFlow(specialists);
        this.flowStateService = flowStateService;
        this.refusalHandback = refusalHandback;
        this.conversationNotes = conversationNotes;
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

    /** O especialista que abre o fluxo, se o fluxo tem dono. */
    Optional<Specialist> owningFlow(FlowState flow) {
        return Optional.ofNullable(byFlow.get(flow));
    }

    /** Chama o especialista da rota, marca o fluxo dele e vigia a recusa; rota sem especialista cai no geral. */
    Flux<String> answer(RouteDecision decision, String message, String userId, Function<String, Flux<String>> onRefusal) {
        return answer(decision, message, userId, null, onRefusal);
    }

    /**
     * Como o outro {@code answer}, com a nota da tarefa retomada ({@code null} quando não há): ela é gravada na
     * memória da conversa do especialista, como mensagem do assistente, antes de ele responder; assim os turnos
     * seguintes e um novo retrato leem o mesmo dado. A gravação acontece na assinatura do fluxo, não na montagem.
     */
    Flux<String> answer(RouteDecision decision, String message, String userId, String resumeNote,
            Function<String, Flux<String>> onRefusal) {
        Specialist specialist = forRoute(decision);
        flowStateService.setFlow(userId, specialist.flow());
        Flux<String> reply = Flux.defer(() -> {
            if (resumeNote != null) {
                conversationNotes.addAssistantNote(specialist.conversationId(userId), resumeNote);
            }
            return specialist.answer(message, userId);
        });
        return refusalHandback.guard(reply, specialist.conversationId(userId), message, onRefusal);
    }

    /**
     * Grava a nota do assistente na conversa onde o especialista da rota guarda as trocas, sem chamá-lo: o descarte
     * da tarefa em espera fica na memória de quem cuidava dela.
     */
    void leaveNote(RouteDecision route, String userId, String note) {
        conversationNotes.addAssistantNote(forRoute(route).conversationId(userId), note);
    }

    /** Rota sem especialista cai no assistente geral. */
    private Specialist forRoute(RouteDecision route) {
        return byRoute.getOrDefault(route, byRoute.get(RouteDecision.SIMPLE_AGRO));
    }
}
