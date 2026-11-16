package com.safralogic.backend.modules.ndvi.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Provedor do índice de vegetação (Sentinel-2 L2A no Planetary Computer da Microsoft) e limites da consulta.
 * Não há chave: a leitura é anônima, e o provedor limita por IP (HTTP 429), por isso o cache e o limite.
 *
 * @param enabled              liga e desliga a função (NDVI_ENABLED)
 * @param maxConcurrentReads   leituras de pixel em voo ao mesmo tempo, somando todos os usuários
 * @param requestDeadlineSeconds quanto o pedido espera pelas leituras; o resto cai no cache em segundo plano
 * @param maxWindowDays        maior período aceito por série
 * @param sceneCacheHours      por quanto tempo a lista de cenas de um ponto e período é reaproveitada
 * @param readingCacheDays     por quanto tempo o pixel de uma cena é reaproveitado (a cena não muda)

 * @param readQueueCapacity    leituras esperando vaga no pool; além disso a cena fica pendente
 * @param requestsPerMinutePerUser pedidos da série por minuto, por usuário
 * @param maxReadsInFlightPerUser  leituras que um usuário pode ter em voo ao mesmo tempo
 * @param cooldownSeconds      pausa nas consultas depois de um 429, quando o provedor não manda Retry-After
 */
@ConfigurationProperties(prefix = "ndvi")
public record NdviProperties(
        @DefaultValue("true") boolean enabled,
        String stacUrl,
        String dataUrl,
        String collection,
        int connectTimeoutSeconds,
        int readTimeoutSeconds,
        @DefaultValue("6") int maxConcurrentReads,
        @DefaultValue("20") long requestDeadlineSeconds,
        @DefaultValue("366") int maxWindowDays,
        @DefaultValue("6") int sceneCacheHours,
        @DefaultValue("7") int readingCacheDays,
        @DefaultValue("60") int cooldownSeconds,
        @DefaultValue("300") int readQueueCapacity,
        @DefaultValue("20") int requestsPerMinutePerUser,
        @DefaultValue("4") int maxReadsInFlightPerUser) {
}
