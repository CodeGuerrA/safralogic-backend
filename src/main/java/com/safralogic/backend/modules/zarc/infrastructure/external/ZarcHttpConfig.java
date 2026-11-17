package com.safralogic.backend.modules.zarc.infrastructure.external;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Monta a leitura da fonte do ZARC a partir da configuração: o cliente HTTP (que nunca segue redirecionamento sozinho:
 * a {@link ZarcHttpFetcher} confere cada salto na {@link ZarcUrlPolicy}), o buscador e o adaptador. O adaptador
 * recebe só os valores que usa.
 */
@Configuration(proxyBeanMethods = false)
class ZarcHttpConfig {

    @Bean
    ZarcUrlPolicy zarcUrlPolicy(ZarcSourceProperties properties) {
        return ZarcUrlPolicy.forPortal(properties.portalUrl());
    }

    @Bean
    ZarcHttpFetcher zarcHttpFetcher(ZarcSourceProperties properties, ZarcUrlPolicy urlPolicy) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.connectTimeoutSeconds()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return new ZarcHttpFetcher(client, urlPolicy, Duration.ofSeconds(properties.readTimeoutSeconds()),
                Duration.ofSeconds(properties.downloadTimeoutSeconds()), properties.catalogMaxBytes(),
                properties.downloadMaxBytes());
    }

    @Bean
    MapaZarcSourceAdapter mapaZarcSourceAdapter(ZarcSourceProperties properties, ZarcHttpFetcher fetcher,
            ZarcUrlPolicy urlPolicy, ObjectMapper objectMapper) {
        return new MapaZarcSourceAdapter(fetcher, urlPolicy, objectMapper, properties.portalUrl(),
                properties.datasetId(), properties.maxLineChars());
    }
}
