package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.compaction.CompactionRequest;
import org.springframework.ai.session.compaction.CompactionResult;
import org.springframework.ai.session.compaction.CompactionStrategy;

import lombok.RequiredArgsConstructor;

/**
 * Tira do prompt a última ocorrência de {@code question} que ficou sem resposta (a que o especialista recusou),
 * com o que ela provocou depois dentro do mesmo turno, e preserva todo o resto, inclusive a pergunta de outro
 * pedido em andamento. O log da sessão só recebe eventos ("Compaction never deletes"): os eventos cobertos ficam
 * gravados, mas a visão ativa deixa de incluí-los.
 *
 * <p>
 * A resposta recusada nem chega ao log (filtro de mensagem do advisor); só a pergunta, gravada antes da resposta,
 * precisa sair. A pergunta é achada pelo texto, e não por ser a última: com dois pedidos da mesma pessoa ao mesmo
 * tempo, a última pergunta pode ser a do outro. Se o turno dela já tem resposta, não muda nada.
 */
@RequiredArgsConstructor
final class ForgetUnansweredQuestionStrategy implements CompactionStrategy {

    static final String NAME = "forget-unanswered-question";

    private final String question;

    @Override
    public CompactionResult compact(CompactionRequest request) {
        List<SessionEvent> events = request.events();
        int start = lastQuestionWithText(events);
        if (start < 0) {
            return CompactionResult.unchanged();
        }
        int end = nextTurnStart(events, start);
        if (answered(events.subList(start + 1, end))) {
            return CompactionResult.unchanged();
        }
        List<SessionEvent> preserved = new ArrayList<>(events.subList(0, start));
        preserved.addAll(events.subList(end, events.size()));
        return new CompactionResult(events.subList(start, end), List.of(), preserved, List.of(), 0, NAME);
    }

    private int lastQuestionWithText(List<SessionEvent> events) {
        for (int i = events.size() - 1; i >= 0; i--) {
            SessionEvent event = events.get(i);
            if (event.isTurnStart() && event.hasMessage() && question.equals(event.getMessage().getText())) {
                return i;
            }
        }
        return -1;
    }

    private static int nextTurnStart(List<SessionEvent> events, int question) {
        for (int i = question + 1; i < events.size(); i++) {
            if (events.get(i).isTurnStart()) {
                return i;
            }
        }
        return events.size();
    }

    private static boolean answered(List<SessionEvent> insideTurn) {
        return insideTurn.stream()
                .anyMatch(event -> event.hasMessage() && event.getMessageType() == MessageType.ASSISTANT
                        && !event.hasToolCalls());
    }
}
