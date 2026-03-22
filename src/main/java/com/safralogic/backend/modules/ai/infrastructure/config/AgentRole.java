package com.safralogic.backend.modules.ai.infrastructure.config;

/**
 * Identifica o papel de cada agente no sistema SafraLogic.
 * Usado pela AiModelStrategy para resolver o modelo de IA adequado por papel.
 */
public enum AgentRole {
    SUPERVISOR,
    EXPERT,
    REVIEWER
}
