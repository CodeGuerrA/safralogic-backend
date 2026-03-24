package com.safralogic.backend.modules.ai.domain.dto;

import java.util.List;

/**
 * DTO de Domínio (Pilar 4): Representa os dados de entrada para o Agente de IA.
 * É um Record Java puro, isolado de annotations do Swagger ou do Spring Web.
 */
public record AgentPromptDomainRequest(String message, List<String> images) {
}
