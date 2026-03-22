package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

/**
 * Contrato para estratégias de seleção de modelo de IA.
 * Permite trocar dinamicamente o modelo/provider por papel do agente
 * sem alterar o código dos workers.
 */
public interface AiModelStrategy {
    String resolveModel(AgentRole role);
}
