package com.safralogic.backend.modules.zarc.infrastructure.external;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * O que a leitura da Tábua de Risco do ZARC (dados abertos do MAPA, CC-BY, sem chave) lê da configuração (prefixo
 * {@code zarc}).
 *
 * portalUrl e datasetId: o catálogo CKAN do MAPA, de onde sai o link de cada safra.
 * connectTimeoutSeconds: abrir a conexão. readTimeoutSeconds: esperar o cabeçalho da resposta. downloadTimeoutSeconds:
 * prazo total do download de uma safra, porque o prazo da requisição do Java não cobre a leitura do corpo.
 */
@ConfigurationProperties(prefix = "zarc")
public record ZarcSourceProperties(
        @DefaultValue("https://dados.agricultura.gov.br") String portalUrl,
        @DefaultValue("tabua-de-risco-zoneamento-agricola-de-risco-climatico") String datasetId,
        @DefaultValue("20") int connectTimeoutSeconds,
        @DefaultValue("900") int readTimeoutSeconds,
        @DefaultValue("1800") int downloadTimeoutSeconds) {
}
