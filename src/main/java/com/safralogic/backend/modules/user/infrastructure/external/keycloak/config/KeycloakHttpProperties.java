package com.safralogic.backend.modules.user.infrastructure.external.keycloak.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Prazo das chamadas HTTP ao Keycloak, nas duas pontas que falam com ele: o RestTemplate do login,
 * refresh e logout (KeycloakHttpExecutor) e o cliente da API de administração (KeycloakClientProvider).
 *
 * O padrão vale mesmo sem a propriedade: esquecer de configurar não pode voltar a significar
 * "esperar para sempre".
 */
@ConfigurationProperties(prefix = "keycloak.http")
public record KeycloakHttpProperties(
        @DefaultValue("3s") Duration connectTimeout,
        @DefaultValue("10s") Duration readTimeout) {
}
