package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Embrapa AgroAPI (token, RespondeAgro e AGROFIT). Os prazos valem para as três chamadas, que usam
 * o mesmo RestClient (AiConfig.restClient) e têm padrão mesmo sem a propriedade.
 *
 * agrofitSearchBudget: teto de tempo da busca inteira do AGROFIT. Cada página pode levar até o prazo
 * de leitura, e a busca percorre até 10 páginas.
 */
@ConfigurationProperties(prefix = "agroapi")
public record AgroApiProperties(
                String tokenUrl,
                String baseUrl,
                String agrofitBaseUrl,
                String clientId,
                String clientSecret,
                @DefaultValue("5s") Duration connectTimeout,
                @DefaultValue("20s") Duration readTimeout,
                @DefaultValue("30s") Duration agrofitSearchBudget) {
}
