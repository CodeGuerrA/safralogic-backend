package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Estratégia de modelo fixo: cada papel do agente usa o modelo
 * configurado em safra.ai.models.* no application.properties.
 * Ativa por padrão quando safra.ai.model-strategy=fixed (ou não configurado).
 */
@Component
@ConditionalOnProperty(name = "safra.ai.model-strategy", havingValue = "fixed", matchIfMissing = true)
public class FixedModelStrategy implements AiModelStrategy {

    private final AiModelProperties properties;

    public FixedModelStrategy(AiModelProperties properties) {
        this.properties = properties;
    }

    @Override
    public String resolveModel(AgentRole role) {
        return switch (role) {
            case SUPERVISOR -> properties.models().supervisor();
            case EXPERT     -> properties.models().expert();
            case REVIEWER   -> properties.models().reviewer();
        };
    }
}
