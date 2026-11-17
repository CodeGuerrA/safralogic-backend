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
 * catalogMaxBytes: teto do catálogo, que vem inteiro para a memória. downloadMaxBytes: teto do arquivo de uma safra
 * (cada uma tem cerca de 250 MB). maxLineChars: teto de uma linha do CSV; linha maior conta como ilegível.
 */
@ConfigurationProperties(prefix = "zarc")
public record ZarcSourceProperties(
        @DefaultValue("https://dados.agricultura.gov.br") String portalUrl,
        @DefaultValue("tabua-de-risco-zoneamento-agricola-de-risco-climatico") String datasetId,
        @DefaultValue("20") int connectTimeoutSeconds,
        @DefaultValue("900") int readTimeoutSeconds,
        @DefaultValue("1800") int downloadTimeoutSeconds,
        @DefaultValue("10485760") long catalogMaxBytes,
        @DefaultValue("1073741824") long downloadMaxBytes,
        @DefaultValue("65536") int maxLineChars) {
}
