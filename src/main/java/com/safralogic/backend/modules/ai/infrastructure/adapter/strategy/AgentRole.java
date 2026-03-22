package com.safralogic.backend.modules.ai.infrastructure.adapter.strategy;

/**
 * Identifica o papel de cada agente no sistema SafraLogic.
 * Usado pela AiModelStrategy para resolver o modelo de IA adequado por papel.
 */
public enum AgentRole {
    SUPERVISOR,
    EXPERT,
    REVIEWER
}
