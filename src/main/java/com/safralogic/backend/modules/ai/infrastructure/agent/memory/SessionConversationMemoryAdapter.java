package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import org.springframework.ai.session.SessionService;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.ConversationMemoryPort;

import lombok.RequiredArgsConstructor;

/**
 * A porta da memória da conversa sobre a session memory do Spring AI. A resposta com a marca já foi barrada pelo
 * filtro dos advisors ({@link ConversationMemoryAdvisors}); aqui sai do prompt a pergunta que ficou sem resposta,
 * numa compactação própria (o log só recebe eventos, nada se apaga).
 */
@Component
@RequiredArgsConstructor
class SessionConversationMemoryAdapter implements ConversationMemoryPort {

    private final SessionService sessionService;

    @Override
    public void forgetUnansweredQuestion(String conversationId, String question) {
        if (sessionService.findById(conversationId) == null) {
            return;
        }
        sessionService.compact(conversationId, request -> true, new ForgetUnansweredQuestionStrategy(question));
    }
}
