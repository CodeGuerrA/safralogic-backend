package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.AgroTermosWorker;
import com.safralogic.backend.modules.ai.application.worker.AgrofitWorker;
import com.safralogic.backend.modules.ai.application.worker.RespondeAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class OrchestratorTools {

    private final AgroTermosWorker agroTermosWorker;
    private final AgrofitWorker agrofitWorker;
    private final RespondeAgroWorker respondeAgroWorker;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Aciona o Dicionário Especialista em Terminologia Agronômica (Embrapa). Use para buscar nomes científicos, definir doenças, pragas ou práticas agrícolas.")
    public String consultarDicionarioAgrotermos(String termoOuConceito, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        String result = extractTextOnly(agroTermosWorker.queryAsSubAgent(termoOuConceito, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        return result;
    }

    @Tool(description = "Aciona o Especialista em Manejo Agronômico (Embrapa). Use para orientações de cultivo, época de plantio, rotação de culturas e manejo integrado de pragas.")
    public String consultarEspecialistaManejo(String duvidaOuManejo, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarEspecialistaManejo\"}");
        String result = extractTextOnly(respondeAgroWorker.queryAsSubAgent(duvidaOuManejo, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarEspecialistaManejo\"}");
        return result;
    }

    @Tool(description = "Aciona o Auditor Regulatório do MAPA (AGROFIT). Use EXCLUSIVAMENTE para descobrir quais defensivos químicos ou biológicos estão autorizados para uma PRAGA e CULTURA.")
    public String consultarLegislacaoAgrofit(String pragaECultura, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarLegislacaoAgrofit\"}");
        String result = extractTextOnly(agrofitWorker.queryAsSubAgent(pragaECultura, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarLegislacaoAgrofit\"}");
        return result;
    }

    private String extractUserId(ToolContext toolContext) {
        Object userId = toolContext.getContext().get("userId");
        return userId != null ? userId.toString() : "UNKNOWN";
    }

    /**
     * Collects only the text chunks from the sub-agent stream.
     * Tool events from inner tools are already flowing to the outer sink
     * via the shared requestId in toolContext — they do NOT appear in this stream.
     * The filter is a safety net only.
     */
    private String extractTextOnly(Flux<String> agentStream) {
        return agentStream
                .filter(chunk -> !chunk.trim().startsWith("{\"event\":"))
                .collectList()
                .map(list -> String.join("", list))
                .block();
    }
}
