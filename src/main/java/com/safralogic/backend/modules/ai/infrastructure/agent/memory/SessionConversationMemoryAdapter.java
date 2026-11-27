package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionService;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.ConversationHistory;
import com.safralogic.backend.modules.ai.application.port.ConversationLine;
import com.safralogic.backend.modules.ai.application.port.ConversationLine.Speaker;
import com.safralogic.backend.modules.ai.application.port.ConversationMemoryPort;
import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.application.port.DirectAnswerMemory;

import lombok.RequiredArgsConstructor;

/**
 * A porta da memória da conversa sobre a session memory do Spring AI: o mesmo log que os advisors
 * ({@link ConversationMemoryAdvisors}) leem e gravam, e por isso a única memória que o modelo enxerga. A resposta
 * com a marca já foi barrada pelo filtro dos advisors; aqui sai do prompt a pergunta que ficou sem resposta,
 * numa compactação própria (o log só recebe eventos, nada se apaga), entram as notas do assistente e a resposta
 * direta das ferramentas, e se leem as últimas falas para o retrato da tarefa em espera.
 */
@Component
@RequiredArgsConstructor
public class SessionConversationMemoryAdapter implements ConversationMemoryPort, ConversationNotes, ConversationHistory,
        DirectAnswerMemory {

    private final SessionService sessionService;

    @Override
    public void forgetUnansweredQuestion(String conversationId, String question) {
        if (sessionService.findById(conversationId) == null) {
            return;
        }
        sessionService.compact(conversationId, request -> true, new ForgetUnansweredQuestionStrategy(question));
    }

    /** Uma nota antes da primeira pergunta cria a conversa: os advisors a encontram e a nota entra na janela. */
    @Override
    public void addAssistantNote(String conversationId, String text) {
        sessionService.findOrCreate(CreateSessionRequest.builder().id(conversationId).build());
        sessionService.appendMessage(conversationId, new AssistantMessage(text));
    }

    @Override
    public void recordDirectAnswer(String conversationId, String question, String shownText) {
        if (shownText == null || shownText.isBlank() || sessionService.findById(conversationId) == null) {
            return;
        }
        if (endsWithUnansweredQuestion(sessionService.getMessages(conversationId), question)) {
            sessionService.appendMessage(conversationId, new AssistantMessage(shownText));
        }
    }

    /**
     * A pergunta é a última fala da pessoa e, depois dela, só veio a troca com as ferramentas (o log guarda o pedido e
     * o resultado): a ferramenta respondeu direto e nenhuma resposta do modelo entrou.
     */
    private static boolean endsWithUnansweredQuestion(List<Message> messages, String question) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message message = messages.get(i);
            if (message.getMessageType() == MessageType.USER) {
                return question.equals(message.getText());
            }
            if (!isToolExchange(message)) {
                return false;
            }
        }
        return false;
    }

    private static boolean isToolExchange(Message message) {
        return message.getMessageType() == MessageType.TOOL
                || message instanceof AssistantMessage assistant && assistant.hasToolCalls();
    }

    @Override
    public List<ConversationLine> recentMessages(String conversationId, int limit) {
        if (sessionService.findById(conversationId) == null) {
            return List.of();
        }
        List<ConversationLine> lines = sessionService.getMessages(conversationId).stream()
                .filter(SessionConversationMemoryAdapter::isSpoken)
                .map(message -> new ConversationLine(
                        message.getMessageType() == MessageType.USER ? Speaker.PERSON : Speaker.ASSISTANT,
                        message.getText()))
                .toList();
        return lines.subList(Math.max(0, lines.size() - limit), lines.size());
    }

    private static boolean isSpoken(Message message) {
        return (message.getMessageType() == MessageType.USER || message.getMessageType() == MessageType.ASSISTANT)
                && !isToolExchange(message);
    }
}
