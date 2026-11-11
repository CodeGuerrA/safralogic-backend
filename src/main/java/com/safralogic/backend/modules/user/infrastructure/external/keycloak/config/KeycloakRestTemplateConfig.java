package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * O único RestTemplate do projeto é o do Keycloak (KeycloakHttpExecutor: login, refresh e logout).
 * Antes era um new RestTemplate(), sem prazo: um Keycloak travado prendia a requisição para sempre.
 */
@Configuration
public class KeycloakRestTemplateConfig {

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder, KeycloakHttpProperties keycloakHttp) {
        return builder
                .connectTimeout(keycloakHttp.connectTimeout())
                .readTimeout(keycloakHttp.readTimeout())
                .build();
    }
}
