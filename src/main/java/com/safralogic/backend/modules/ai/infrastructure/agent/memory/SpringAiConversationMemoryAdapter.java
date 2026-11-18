package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.port.ConversationMemoryPort;

import lombok.RequiredArgsConstructor;

/**
 * A porta da memória da conversa sobre o repositório que o {@code ChatMemory} dos agentes usa. Mexe direto no
 * repositório, numa troca só, para não abrir a janela entre apagar e regravar em que outra mensagem do mesmo
 * usuário se perderia.
 */
@Component
@RequiredArgsConstructor
public class SpringAiConversationMemoryAdapter implements ConversationMemoryPort {

    private final CaffeineChatMemoryRepository repository;

    @Override
    public void forgetLastExchangeAnsweredWith(String conversationId, String marker) {
        repository.update(conversationId, messages -> withoutLastExchangeAnsweredWith(messages, marker));
    }

    private static List<Message> withoutLastExchangeAnsweredWith(List<Message> messages, String marker) {
        int answer = lastAnswerWith(messages, marker);
        if (answer < 0) {
            return messages;
        }
        List<Message> kept = new ArrayList<>(messages);
        boolean askedRightBefore = answer > 0 && kept.get(answer - 1).getMessageType() == MessageType.USER;
        kept.subList(askedRightBefore ? answer - 1 : answer, answer + 1).clear();
        return kept;
    }

    private static int lastAnswerWith(List<Message> messages, String marker) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message message = messages.get(i);
            if (message.getMessageType() == MessageType.ASSISTANT && message.getText() != null
                    && message.getText().contains(marker)) {
                return i;
            }
        }
        return -1;
    }
}
