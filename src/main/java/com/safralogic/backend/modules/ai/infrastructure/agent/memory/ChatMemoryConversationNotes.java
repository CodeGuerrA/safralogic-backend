package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.ConversationNotes;

import lombok.RequiredArgsConstructor;

/**
 * As anotações da conversa sobre o {@code ChatMemory} que os especialistas de coleta usam (a janela de 20
 * mensagens do {@code AiConfig}): a nota entra na mesma janela que o modelo lê nos turnos seguintes.
 */
@Component
@RequiredArgsConstructor
public class ChatMemoryConversationNotes implements ConversationNotes {

    private final ChatMemory chatMemory;

    @Override
    public void addAssistantNote(String conversationId, String text) {
        chatMemory.add(conversationId, new AssistantMessage(text));
    }
}
