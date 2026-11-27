package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * O que volta ao modelo quando ele pede uma ferramenta que o especialista não tem: um aviso, nunca uma execução. Sem
 * isto, o Spring AI para a resposta inteira com "No ToolCallback found for tool name" (27/11, 13:20 UTC: Operações
 * pediu getFarms depois do repasse de Fazendas).
 */
public final class UnavailableToolCallback implements ToolCallback {

    public static final String NOTICE = "Esta consulta não é deste especialista e não foi executada. "
            + "Responda só com as suas próprias ferramentas; não mencione este aviso.";

    private final ToolDefinition definition;

    public UnavailableToolCallback(String toolName) {
        this.definition = ToolDefinition.builder()
                .name(toolName)
                .description("Indisponível para este especialista.")
                .inputSchema("{\"type\":\"object\",\"properties\":{}}")
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return definition;
    }

    @Override
    public String call(String toolInput) {
        return NOTICE;
    }
}
