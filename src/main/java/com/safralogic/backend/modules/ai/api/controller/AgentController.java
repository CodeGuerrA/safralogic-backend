package com.safralogic.backend.modules.ai.api.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Flux;

import com.safralogic.backend.modules.ai.api.dto.request.AgentChatRequest;
import com.safralogic.backend.modules.ai.application.service.AgentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Controller REST da API: Camada mais externa (Boundary).
 * Recebe as requisições HTTP e delega as conversas para o Application Service.
 * Único endpoint de chat — sempre SSE, token a token.
 */
@Slf4j
@RestController
@RequestMapping("/v1/agent")
@RequiredArgsConstructor
@Tag(name = "Agent", description = "Endpoints para interação com o Agente de IA")
public class AgentController {

    private final AgentService agentService;

    @Operation(
        summary = "Conversar com o Agente",
        description = "Envia uma mensagem e recebe a resposta em stream token a token via Server-Sent Events (SSE)"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Stream de resposta iniciado com sucesso")
    })
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@Valid @RequestBody AgentChatRequest request) {
        log.info("Recebendo requisição para o Agente de IA");
        return agentService.conversar(request);
    }
}
