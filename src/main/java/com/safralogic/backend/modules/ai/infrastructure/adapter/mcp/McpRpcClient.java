package com.safralogic.backend.modules.ai.infrastructure.adapter.mcp;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

@Slf4j
@Component
public class McpRpcClient {

    private final WebClient webClient;

    public McpRpcClient(WebClient.Builder webClientBuilder, McpProperties properties) {
        this.webClient = webClientBuilder
                .baseUrl(properties.agronomia().serverUrl())
                .build();
    }

    public Mono<String> sendRpc(String sessionId, String jsonRpc) {
        if (sessionId == null || sessionId.isBlank()) {
            return Mono.error(
                    new IllegalStateException("MCP SSE sessao não está conectada. Nao foi possivel enviar RPC."));
        }

        return webClient.post()
                .uri("/messages/?session_id=" + sessionId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(jsonRpc)
                .retrieve()
                .bodyToMono(String.class)
                .doOnError(error -> log.error("Erro ao enviar MCP RPC: {}", error.getMessage()));
    }
}
