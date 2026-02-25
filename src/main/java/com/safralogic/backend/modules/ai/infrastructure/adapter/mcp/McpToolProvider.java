package com.safralogic.backend.modules.ai.infrastructure.adapter.mcp;

import java.util.concurrent.atomic.AtomicInteger;

import jakarta.annotation.PostConstruct;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpToolProvider {

    private final McpSseClient sseClient;
    private final McpRpcClient rpcClient;
    private final AtomicInteger messageIdCounter = new AtomicInteger(1);

    @PostConstruct
    public void init() {
        log.info("Inicializando McpToolProvider e conectando ao SSE...");
        sseClient.connect();
    }

    public Mono<String> listTools() {
        int messageId = messageIdCounter.getAndIncrement();
        String payload = """
                {
                  "jsonrpc":"2.0",
                  "id":%d,
                  "method":"tools/list"
                }
                """.formatted(messageId);

        return rpcClient.sendRpc(sseClient.getSessionId(), payload)
                .doOnSuccess(res -> log.debug("MCP tools listed successfully"))
                .doOnError(err -> log.error("Failed to list MCP tools: {}", err.getMessage()));
    }

    public Mono<String> callTool(String name, String argsJson) {
        int messageId = messageIdCounter.getAndIncrement();

        // Em JSON-RPC para MCP, os argumentos devem ser passados dentro do bloco
        // 'params' no formato adequado.
        // Como recebemos uma String JSON (argsJson), incluímos diretamente.
        String payload = """
                {
                  "jsonrpc":"2.0",
                  "id":%d,
                  "method":"tools/call",
                  "params":{
                    "name":"%s",
                    "arguments":%s
                  }
                }
                """.formatted(messageId, name, argsJson);

        log.info("Chamando ferramenta MCP: {} com argumentos: {}", name, argsJson);

        return rpcClient.sendRpc(sseClient.getSessionId(), payload)
                .doOnSuccess(res -> log.info("Retorno da ferramenta MCP {}: OK", name))
                .doOnError(err -> log.error("Erro na ferramenta MCP {}: {}", name, err.getMessage()));
    }

    public void reconnect() {
        log.warn("Reconectando manualmente ao servidor MCP (SSE)");
        sseClient.connect();
    }
}
