package com.safralogic.backend.modules.ai.infrastructure.adapter.mcp;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import lombok.extern.slf4j.Slf4j;

/**
 * Configuração que conecta o servidor MCP Python (SSE) ao ecossistema do Spring
 * AI.
 *
 * Cria um McpSyncClient usando HttpClientSseClientTransport e expõe as
 * ferramentas
 * do MCP como List de ToolCallback para serem injetadas no ChatClient do
 * agente.
 */
@Slf4j
@Configuration
public class McpClientConfig {

    @Bean
    public HttpClientSseClientTransport mcpSseTransport(McpProperties properties) {
        log.info("Criando transporte SSE para MCP Agronomia em: {}", properties.agronomia().serverUrl());
        ObjectMapper objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return new HttpClientSseClientTransport(HttpClient.newBuilder(), properties.agronomia().serverUrl(), objectMapper);
    }

    @Bean(destroyMethod = "close")
    public McpSyncClient mcpAgronomiaClient(HttpClientSseClientTransport transport) {
        McpSyncClient client = McpClient.sync(transport).build();
        try {
            client.initialize();
            log.info("McpSyncClient (Agronomia) conectado via SSE");
        } catch (Exception e) {
            log.warn("Falha ao inicializar MCP Agronomia (SSE): {}. O agente funcionará sem estas ferramentas.",
                    e.getMessage());
        }
        return client;
    }

    @Bean
    public List<ToolCallback> mcpToolCallbacks(
            @Qualifier("mcpAgronomiaClient") McpSyncClient agronomiaClient) {

        List<ToolCallback> totalCallbacks = new ArrayList<>();

        try {
            var agronomiaProvider = new SyncMcpToolCallbackProvider(agronomiaClient);
            ToolCallback[] rawCallbacks = agronomiaProvider.getToolCallbacks();

            for (ToolCallback raw : rawCallbacks) {
                totalCallbacks.add(new McpToolLoggingWrapper(raw));
            }

            log.info("Registradas {} ferramentas de Agronomia (com log de auditoria)",
                    totalCallbacks.size());
        } catch (Exception e) {
            log.error("Erro ao carregar ferramentas de Agronomia: {}", e.getMessage());
        }

        return totalCallbacks;
    }
}
