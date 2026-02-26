package com.safralogic.backend.modules.ai.api.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.ai.api.dto.request.AgentChatRequest;
import com.safralogic.backend.modules.ai.api.dto.response.AgentChatResponse;
import com.safralogic.backend.modules.ai.application.service.AgentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Controller REST da API: Camada mais externa (Boundary).
 * Recebe as requisições HTTP e delega as conversas para o Application Service
 * respectivo.
 */
@Slf4j
@RestController
@RequestMapping("/v1/agent")
@RequiredArgsConstructor
@Tag(name = "Agent", description = "Endpoints para interação com o Agente de IA")
public class AgentController {

    private final AgentService agentService;

    @Operation(summary = "Conversar com o Agente", description = "Envia uma mensagem para o Agente de IA e retorna a resposta")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Resposta do Agente gerada com sucesso")
    })
    @PostMapping("/chat")
    public ResponseEntity<AgentChatResponse> chat(@Valid @RequestBody AgentChatRequest request) {
        // [1] Ponto de entrada REST, loga que o JSON bateu na nossa porta HTTP
        log.info("Recebendo requisição REST para enviar mensagem ao Agente de IA");

        // [2] O Controller não possui lógica de negócio ou de infra. Ele apenas chama o
        // Application Service (Orquestrador)
        // e passa os objetos de entrada oriundos do Body da Requisição (API DTO)
        AgentChatResponse response = agentService.conversar(request);

        // [3] Envolve o objeto de retorno formatado e encapsula em um ResponseEntity
        // retornado HTTP Status 200 (OK)
        return ResponseEntity.ok(response);
    }
}
