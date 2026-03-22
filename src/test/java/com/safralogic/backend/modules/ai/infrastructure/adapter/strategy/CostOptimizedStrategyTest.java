package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CostOptimizedStrategyTest {

    private CostOptimizedStrategy strategy;

    @BeforeEach
    void setUp() {
        AiModelProperties properties = new AiModelProperties(
                "cost-optimized",
                new AiModelProperties.Models("gpt-4o-mini", "gpt-4o", "gpt-4o-mini"));
        strategy = new CostOptimizedStrategy(properties);
    }

    @Test
    @DisplayName("Deve retornar modelo caro para EXPERT")
    void should_return_expensive_model_for_expert() {
        assertEquals("gpt-4o", strategy.resolveModel(AgentRole.EXPERT));
    }

    @Test
    @DisplayName("Deve retornar modelo barato para SUPERVISOR")
    void should_return_cheap_model_for_supervisor() {
        assertEquals("gpt-4o-mini", strategy.resolveModel(AgentRole.SUPERVISOR));
    }

    @Test
    @DisplayName("Deve retornar modelo barato para REVIEWER")
    void should_return_cheap_model_for_reviewer() {
        assertEquals("gpt-4o-mini", strategy.resolveModel(AgentRole.REVIEWER));
    }
}
