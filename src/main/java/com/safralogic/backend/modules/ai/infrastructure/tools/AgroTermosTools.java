package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrotermos.AgroTermosClient;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgroTermosTools {

    private static final int MAX_RESULTS = 5;

    private final AgroTermosClient agroTermosClient;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Search for terms in Agrotermos using a partial match (keyword search). "
            + "Use this as the FIRST step to discover the exact technical term or scientific name of a disease, pest, or crop. "
            + "PARAM label: the keyword or partial term to search for (e.g. 'Ferrugem', 'Soja', 'Lagarta').")
    public String searchTermoParcial(String label, ToolContext toolContext) {
        log.debug("AGROTERMOS termo parcial — label: {}", label);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchTermoParcial\"}");

        try {
            List<JsonNode> results = agroTermosClient.termoParcial(label, MAX_RESULTS);
            return formatResults(results, label, "searchTermoParcial", requestId);
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchTermoParcial\"}");
            throw e;
        }
    }

    @Tool(description = "Retrieve an agronomic term from Embrapa Agrotermos WITH ALL ITS RELATIONSHIPS to other terms. "
            + "Returns the full concept map: Broader Topic (termo mais amplo), Narrower Topic (subtópicos), "
            + "synonyms (sinônimos), and related concepts. "
            + "Use when the user asks 'como se relaciona X com Y', 'quais são os tipos de X', or wants a mind map of a concept. "
            + "PARAM label: the term name to retrieve with all relationships (e.g. 'Resistência a Herbicidas', 'Manejo Integrado de Pragas').")
    public String searchTermoComRelacoes(String label, ToolContext toolContext) {
        log.debug("AGROTERMOS termo com relações search — label: {}", label);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchTermoComRelacoes\"}");

        try {
            List<JsonNode> results = agroTermosClient.termoComRelacoes(label, MAX_RESULTS);
            return formatResults(results, label, "searchTermoComRelacoes", requestId);
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchTermoComRelacoes\"}");
            throw e;
        }
    }

    private String formatResults(List<JsonNode> results, String query, String toolName, String requestId) {
        if (results == null || results.isEmpty()) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"" + toolName + "\"}");
            return "NO_RESULTS: Nenhum resultado para: '" + query + "'.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Resultados do Agrotermos ('").append(query).append("'):\n");

        for (int i = 0; i < results.size(); i++) {
            sb.append("R[").append(i + 1).append("]:");
            // Jackson JsonNode `.toString()` minify the output without wasting tokens on
            // whitespaces
            sb.append(results.get(i).toString()).append("\n");
        }

        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"" + toolName + "\"}");
        return sb.toString().trim();
    }
}
