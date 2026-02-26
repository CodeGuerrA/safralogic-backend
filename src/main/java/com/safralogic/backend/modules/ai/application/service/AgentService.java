package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.api.dto.request.AgentChatRequest;
import com.safralogic.backend.modules.ai.api.dto.response.AgentChatResponse;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainResponse;
import com.safralogic.backend.modules.ai.domain.port.AgentChatPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Application Service (Pilares 3 e 9): Responsável exclusivamente por
 * orquestrar
 * o processo de envio de mensagens para IA. Ele converte os DTOs da API para
 * instâncias de Domínio, chama a porta correspondente e mapeia o retorno para
 * API.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentChatPort agentChatPort;

    public AgentChatResponse conversar(AgentChatRequest request) {
        // [1] Log informando o início do fluxo no core da Aplicação (Use Case)
        log.info("Processando mensagem para o Agente de IA");

        // [2] Pega a DTO que veio da API (AgentChatRequest) e converte para a DTO
        // que o nosso Domínio puro aceita (AgentPromptDomainRequest)
        AgentPromptDomainRequest domainRequest = new AgentPromptDomainRequest(request.mensagem());

        // [3] Envia a mensagem pro contrato abstrato (Porta). Aqui reside a Inversão de
        // Dependência.
        // O Service não faz a mínima ideia de COMO isso vai ser feito, ele só exige que
        // seja feito.
        AgentPromptDomainResponse domainResponse = agentChatPort.sendPrompt(domainRequest);

        // [4] Loga o sucesso atestando que a conexão da Porta <-> Adapter deu certo
        log.info("Resposta do Agente de IA gerada com sucesso");

        // [5] Converte a DTO abstrata que subiu do Domínio de volta para a DTO
        // específica
        // da API que será renderizada em JSON pro Front-end
        return new AgentChatResponse(domainResponse.response());
    }
}
