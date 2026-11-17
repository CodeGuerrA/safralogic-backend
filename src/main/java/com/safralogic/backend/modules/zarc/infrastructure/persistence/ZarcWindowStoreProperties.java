package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** O que a gravação da tábua do ZARC lê da configuração (prefixo {@code zarc}): o tamanho do lote de inserção. */
@ConfigurationProperties(prefix = "zarc")
public record ZarcWindowStoreProperties(@DefaultValue("2000") int batchSize) {
}
