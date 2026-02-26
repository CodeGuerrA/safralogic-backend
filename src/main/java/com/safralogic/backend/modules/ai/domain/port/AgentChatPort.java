package com.safralogic.backend.modules.ai.domain.port;

import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;

import reactor.core.publisher.Flux;


/**
 * Porta de Domínio (Pilar 3 - Dependency Inversion): Define o contrato que a
 * Infraestrutura deve implementar para prover o Agente de IA.
 * Garante que a camada de Aplicação desconheça a tecnologia de IA utilizada
 * (ex: OpenAI, Gemini).
 */
public interface AgentChatPort {

    /**
     * Fluxo reativo: envia a mensagem e retorna um Flux de tokens à medida que
     * são gerados. Workers internos (Expert e Reviewer) permanecem bloqueantes
     * no boundedElastic — o stream do Reviewer inicia assim que o Expert conclui.
     */
    Flux<String> sendPromptStreaming(AgentPromptDomainRequest request);
}
