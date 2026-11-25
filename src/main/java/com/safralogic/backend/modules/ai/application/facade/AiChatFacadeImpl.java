package com.safralogic.backend.modules.ai.application.facade;

import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;
import com.safralogic.backend.modules.ai.application.service.AiService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

/**
 * A entrada do chat: aplica o limite por pessoa e delega ao {@link AiService}. O limite vale antes de qualquer
 * modelo (roteador, leitor de anexo ou especialista): a recusa sai como os outros erros do chat, um texto e o
 * "pronto", e não gasta nada.
 */
@Component
@RequiredArgsConstructor
public class AiChatFacadeImpl implements AiChatFacade {

    private final AiService aiService;
    private final AiUserQuotaPort quota;

    @Override
    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        return withinQuota(userId, () -> aiService.sendMessage(message, fileBase64, mimeType, userId));
    }

    @Override
    public Flux<String> resume(String userId) {
        return withinQuota(userId, () -> aiService.resume(userId));
    }

    /** O "Descartar" não chama modelo, então não gasta a cota. */
    @Override
    public Flux<String> discard(String userId) {
        return aiService.discard(userId);
    }

    private Flux<String> withinQuota(String userId, Supplier<Flux<String>> answer) {
        return Flux.defer(() -> quota.tryConsume(userId)
                ? answer.get()
                : Flux.just("Você chegou ao limite de " + quota.messagesPerHour()
                        + " mensagens por hora no assistente. Tente de novo em alguns minutos.", ChatEvents.DONE));
    }
}
