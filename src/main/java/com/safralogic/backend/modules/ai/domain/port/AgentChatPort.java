package com.safralogic.backend.modules.ai.domain.port;

import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainResponse;


/**
 * Porta de Domínio (Pilar 3 - Dependency Inversion): Define o contrato que a
 * Infraestrutura deve implementar para prover o Agente de IA.
 * Garante que a camada de Aplicação desconheça a tecnologia de IA utilizada
 * (ex: OpenAI, Gemini).
 */
public interface AgentChatPort {

    /**
     * Fluxo bloqueante: envia a mensagem e aguarda a resposta completa do Supervisor
     * (Orquestrador) antes de retornar.
     */
    AgentPromptDomainResponse sendPrompt(AgentPromptDomainRequest request);
}
