package com.safralogic.backend.shared.config.web;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakHttpProperties;

/**
 * O único RestTemplate do projeto é o do Keycloak (KeycloakHttpExecutor: login, refresh e logout).
 * Antes era um new RestTemplate(), sem prazo: um Keycloak travado prendia a requisição para sempre.
 */
@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder, KeycloakHttpProperties keycloakHttp) {
        return builder
                .connectTimeout(keycloakHttp.connectTimeout())
                .readTimeout(keycloakHttp.readTimeout())
                .build();
    }
}
