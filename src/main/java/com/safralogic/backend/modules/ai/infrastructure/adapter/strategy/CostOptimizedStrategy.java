package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Estratégia de otimização de custo: EXPERT usa modelo mais capaz (caro);
 * SUPERVISOR e REVIEWER usam modelo mais barato pois realizam tarefas
 * de roteamento e formatação, não análise técnica pesada.
 * Ativa quando safra.ai.model-strategy=cost-optimized.
 */
@Component
@ConditionalOnProperty(name = "safra.ai.model-strategy", havingValue = "cost-optimized")
public class CostOptimizedStrategy implements AiModelStrategy {

    private final AiModelProperties properties;

    public CostOptimizedStrategy(AiModelProperties properties) {
        this.properties = properties;
    }

    @Override
    public String resolveModel(AgentRole role) {
        return switch (role) {
            case EXPERT                  -> properties.models().expert();
            case SUPERVISOR, REVIEWER    -> properties.models().supervisor();
        };
    }
}
