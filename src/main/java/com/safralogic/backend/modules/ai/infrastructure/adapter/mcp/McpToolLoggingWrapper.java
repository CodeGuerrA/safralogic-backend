package com.safralogic.backend.modules.ai.infrastructure.adapter.mcp;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.lang.NonNull;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Wrapper de Auditoria: Loga a execução de ferramentas MCP para visibilidade no
 * backend.
 */
@Slf4j
@RequiredArgsConstructor
public class McpToolLoggingWrapper implements ToolCallback {

    private final ToolCallback delegate;

    @Override
    @NonNull
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    @NonNull
    public String call(String arguments) {
        String toolName = getToolDefinition().name();
        log.info("MCP TOOL: Executando ferramenta '{}' com argumentos: {}", toolName, arguments);

        try {
            String result = delegate.call(arguments);
            log.info("MCP TOOL: Ferramenta '{}' executada com sucesso.", toolName);
            return result;
        } catch (Exception e) {
            log.error("MCP TOOL: Erro ao executar ferramenta '{}': {}", toolName, e.getMessage());
            throw e;
        }
    }
}
