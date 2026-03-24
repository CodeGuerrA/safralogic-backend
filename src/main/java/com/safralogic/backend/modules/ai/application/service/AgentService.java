package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.api.dto.request.AgentChatRequest;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.domain.port.AgentChatPort;

import reactor.core.publisher.Flux;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Application Service (Pilares 3 e 9): Responsável exclusivamente por
 * orquestrar o processo de envio de mensagens para IA. Converte o DTO da API
 * para instância de Domínio e delega à porta correspondente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentChatPort agentChatPort;

    public Flux<String> conversar(AgentChatRequest request) {
        log.info("Iniciando stream de resposta para o Agente de IA");
        AgentPromptDomainRequest domainRequest = new AgentPromptDomainRequest(request.mensagem(), request.images());
        return agentChatPort.sendPromptStreaming(domainRequest)
                .onErrorResume(e -> {
                    log.error("Erro no stream do AgentService: {}", e.getMessage(), e);
                    return Flux.just("Desculpe, ocorreu um erro ao processar sua solicitação técnica.");
                });
    }
}
