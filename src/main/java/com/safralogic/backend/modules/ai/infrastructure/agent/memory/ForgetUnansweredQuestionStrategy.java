package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.List;

import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.compaction.CompactionRequest;
import org.springframework.ai.session.compaction.CompactionResult;
import org.springframework.ai.session.compaction.CompactionStrategy;

/**
 * Tira do prompt a última pergunta que ficou sem resposta (a que o especialista recusou), com o que ela provocou
 * depois (chamadas de ferramenta), e preserva todo o resto. O log da sessão só recebe eventos ("Compaction never
 * deletes"): os eventos cobertos ficam gravados, mas a visão ativa deixa de incluí-los.
 *
 * <p>
 * A resposta recusada nem chega ao log (filtro de mensagem do advisor); só a pergunta, gravada antes da resposta,
 * precisa sair. Se a última pergunta já tem resposta, não muda nada.
 */
final class ForgetUnansweredQuestionStrategy implements CompactionStrategy {

    static final String NAME = "forget-unanswered-question";

    @Override
    public CompactionResult compact(CompactionRequest request) {
        List<SessionEvent> events = request.events();
        int question = lastQuestion(events);
        if (question < 0 || answered(events.subList(question + 1, events.size()))) {
            return CompactionResult.unchanged();
        }
        return new CompactionResult(events.subList(question, events.size()), List.of(), events.subList(0, question),
                List.of(), 0, NAME);
    }

    private static int lastQuestion(List<SessionEvent> events) {
        for (int i = events.size() - 1; i >= 0; i--) {
            if (events.get(i).isTurnStart()) {
                return i;
            }
        }
        return -1;
    }

    private static boolean answered(List<SessionEvent> afterQuestion) {
        return afterQuestion.stream()
                .anyMatch(event -> event.hasMessage() && event.getMessageType() == MessageType.ASSISTANT
                        && !event.hasToolCalls());
    }
}
