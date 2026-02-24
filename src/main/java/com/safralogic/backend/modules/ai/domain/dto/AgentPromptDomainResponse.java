package com.safralogic.backend.modules.ai.domain.dto;

/**
 * DTO de Domínio (Pilar 4): Abstração da resposta retornada pela IA.
 * Garante que a camada de Aplicação não manipule diretamente as respostas do
 * Spring AI.
 */
public record AgentPromptDomainResponse(String response) {
}
