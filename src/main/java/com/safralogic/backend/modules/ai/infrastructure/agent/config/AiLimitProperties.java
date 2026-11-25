package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limites do assistente.
 *
 * @param messagesPerHourPerUser mensagens que uma pessoa pode mandar por hora; sem valor, 60
 */
@ConfigurationProperties(prefix = "safralogic.ai.limit")
public record AiLimitProperties(Integer messagesPerHourPerUser) {

    /** O padrão, e o número que a mensagem de recusa cita. */
    public static final int DEFAULT_MESSAGES_PER_HOUR = 60;

    public AiLimitProperties {
        messagesPerHourPerUser = messagesPerHourPerUser == null || messagesPerHourPerUser <= 0
                ? DEFAULT_MESSAGES_PER_HOUR
                : messagesPerHourPerUser;
    }
}
