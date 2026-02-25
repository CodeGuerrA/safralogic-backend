package com.safralogic.backend.modules.ai.infrastructure.adapter.mcp;

import java.util.concurrent.atomic.AtomicReference;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

@Slf4j
@Component
public class McpSseClient {

    private final WebClient webClient;
    private final AtomicReference<String> sessionId = new AtomicReference<>(null);

    public McpSseClient(WebClient.Builder webClientBuilder, McpProperties properties) {
        this.webClient = webClientBuilder
                .baseUrl(properties.agronomia().serverUrl())
                .build();
    }

    public void connect() {
        log.info("Connecting to MCP SSE endpoint...");

        ParameterizedTypeReference<ServerSentEvent<String>> type = new ParameterizedTypeReference<>() {
        };

        Flux<ServerSentEvent<String>> eventStream = webClient.get()
                .uri("/sse")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .retrieve()
                .bodyToFlux(type);

        eventStream.subscribe(
                this::handleEvent,
                error -> {
                    log.error("MCP SSE Connection error: {}", error.getMessage());
                    sessionId.set(null);
                    // Aqui poderia ter a lógica de retry com delay,
                    // mas o resubscribe manual do provider é mais seguro.
                },
                () -> {
                    log.info("MCP SSE Connection closed by server");
                    sessionId.set(null);
                });
    }

    private void handleEvent(ServerSentEvent<String> event) {
        log.debug("MCP EVENT recibed [event={} data={}]", event.event(), event.data());

        String eventName = event.event();
        String data = event.data();

        // No FastMCP padrão, o endpoint HTTP é mandado no evento "endpoint"
        // ex: event: endpoint, data: /messages/?session_id=...
        if ("endpoint".equals(eventName) && data != null && data.contains("session_id")) {
            String id = extractSessionId(data);
            this.sessionId.set(id);
            log.info("MCP Session established: {}", id);
        } else if (data != null && data.contains("session_id")) {
            // Caso o evento padrão contenha a URL na data
            String id = extractSessionId(data);
            this.sessionId.set(id);
            log.info("MCP Session established (fallback mode): {}", id);
        }
    }

    private String extractSessionId(String dataUri) {
        try {
            return dataUri.split("session_id=")[1].trim();
        } catch (Exception e) {
            log.error("Falha ao extrair session_id de: {}", dataUri);
            return null;
        }
    }

    public String getSessionId() {
        return sessionId.get();
    }

    public boolean isConnected() {
        return sessionId.get() != null;
    }
}
