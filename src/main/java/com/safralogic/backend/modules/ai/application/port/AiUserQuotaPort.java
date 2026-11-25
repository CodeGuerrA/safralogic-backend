package com.safralogic.backend.modules.ai.application.port;

/**
 * Cota de mensagens do assistente por pessoa (o {@code sub} do token, não o IP): cada mensagem pode custar várias
 * chamadas ao modelo, e atrás do proxy todos os usuários podem vir do mesmo endereço, então o filtro por IP não
 * protege o custo.
 */
public interface AiUserQuotaPort {

    /** Gasta uma mensagem da cota da pessoa; falso quando ela já usou todas as da janela. */
    boolean tryConsume(String userId);

    /** Quantas mensagens a pessoa pode mandar por hora; entra no aviso de limite. */
    default int messagesPerHour() {
        return 60;
    }
}
