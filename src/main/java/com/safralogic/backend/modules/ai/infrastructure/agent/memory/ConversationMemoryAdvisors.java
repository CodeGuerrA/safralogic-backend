package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.MessageFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;

import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingAdvisor;

/**
 * Os advisors de memória que todo agente com conversa usa: a janela do que volta ao prompt e o que nunca se guarda
 * (a recusa de escopo e o CPF/CNPJ digitado no chat).
 */
public final class ConversationMemoryAdvisors {

    /**
     * O que volta ao prompt: os últimos 40 eventos, sem cortar turno ao meio (o {@code lastN} estende a janela até o
     * começo do turno, então um pedido de ferramenta nunca volta sem o resultado). O log guarda a troca com as
     * ferramentas porque o advisor remonta, a partir dele, o prompt de cada volta do laço de ferramentas: sem o
     * pedido de ferramenta no log, o resultado ia sozinho e a Anthropic recusava (400). Uma troca com ferramenta
     * tem 4 eventos (pergunta, pedido, resultado e resposta) e uma simples, 2: 40 cobrem de 10 a 20 trocas.
     */
    static final int WINDOW = 40;

    /** Resposta de recusa de escopo ({@link OutOfScope#MARKER}) nunca entra no log: não ensina o "não se faz aqui". */
    static final MessageFilter KEEP_ANSWERS_IN_SCOPE = message -> !(message.getMessageType() == MessageType.ASSISTANT
            && message.getText() != null && message.getText().contains(OutOfScope.MARKER));

    private ConversationMemoryAdvisors() {
    }

    /**
     * @param documentMasking tira o CPF/CNPJ da mensagem da pessoa; vem junto da memória porque a ordem dele (antes do
     *                        advisor que grava a pergunta) é o que garante que o número também não entra no log da
     *                        conversa
     */
    public static List<Advisor> create(SessionService sessionService, DocumentMaskingAdvisor documentMasking) {
        List<Advisor> advisors = new ArrayList<>();
        advisors.add(documentMasking);
        advisors.addAll(SessionAdvisors.builder(sessionService)
                .memory(memory -> memory
                        .eventFilter(EventFilter.lastN(WINDOW))
                        .messageFilter(KEEP_ANSWERS_IN_SCOPE.and(MessageFilter.skipEmptyMessages())))
                .build());
        return List.copyOf(advisors);
    }
}
