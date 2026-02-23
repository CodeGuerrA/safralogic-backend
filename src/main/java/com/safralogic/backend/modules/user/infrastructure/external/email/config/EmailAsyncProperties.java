package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propriedades do pool de threads para envio assincrono de emails.
 *
 * <p>Mapeado do prefixo {@code email.async} no {@code application.properties}.
 * Valores default sao usados quando nao configurado explicitamente.</p>
 *
 * @param corePoolSize     threads sempre ativas no pool (default: 5)
 * @param maxPoolSize      maximo de threads criadas sob carga (default: 10)
 * @param queueCapacity    tamanho da fila de espera antes de rejeitar tarefas (default: 25)
 * @param threadNamePrefix prefixo para identificar threads de email nos logs (default: "AsyncEmail-")
 *
 * @see EmailAsyncConfig
 */
@ConfigurationProperties(prefix = "email.async")
public record EmailAsyncProperties(
        @DefaultValue("5") int corePoolSize,
        @DefaultValue("10") int maxPoolSize,
        @DefaultValue("25") int queueCapacity,
        @DefaultValue("AsyncEmail-") String threadNamePrefix
) {
}
