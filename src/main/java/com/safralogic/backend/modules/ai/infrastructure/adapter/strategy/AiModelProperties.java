package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de configuração dos modelos de IA por papel do agente.
 * Registrada automaticamente via @ConfigurationPropertiesScan na aplicação.
 */
@ConfigurationProperties(prefix = "safra.ai")
public record AiModelProperties(
        String modelStrategy,
        Models models) {

    public record Models(
            String supervisor,
            String expert,
            String reviewer) {
    }
}
