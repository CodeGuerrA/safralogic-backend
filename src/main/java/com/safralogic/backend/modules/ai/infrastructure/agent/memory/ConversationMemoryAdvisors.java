package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.List;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.MessageFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;

import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;

/** Os advisors de memória que todo agente com conversa usa: a janela do que volta ao prompt e o que nunca se guarda. */
public final class ConversationMemoryAdvisors {

    /**
     * O que volta ao prompt: as últimas 20 mensagens, como o {@code maxMessages(20)} de antes, sem cortar turno ao
     * meio. Vale como mensagens porque o log só guarda pergunta e resposta
     * ({@link ToolExchangeSkippingSessionRepository}).
     */
    static final int WINDOW = 20;

    /** Resposta de recusa de escopo ({@link OutOfScope#MARKER}) nunca entra no log: não ensina o "não se faz aqui". */
    static final MessageFilter KEEP_ANSWERS_IN_SCOPE = message -> !(message.getMessageType() == MessageType.ASSISTANT
            && message.getText() != null && message.getText().contains(OutOfScope.MARKER));

    private ConversationMemoryAdvisors() {
    }

    public static List<Advisor> create(SessionService sessionService) {
        return SessionAdvisors.builder(sessionService)
                .memory(memory -> memory
                        .eventFilter(EventFilter.lastN(WINDOW))
                        .messageFilter(KEEP_ANSWERS_IN_SCOPE.and(MessageFilter.skipEmptyMessages())))
                .build();
    }
}
