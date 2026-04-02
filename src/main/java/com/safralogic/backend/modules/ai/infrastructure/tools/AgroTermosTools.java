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
    private static final int MAX_RESULTS_RELACOES = 2;

    private final AgroTermosClient agroTermosClient;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "ALWAYS CALL FIRST: Search for agronomic terms by keyword in Embrapa Agrotermos. "
            + "Returns matching terms with: id, label (official name), definicao, dataregistro, tesauroorigem. "
            + "Use the 'id' and 'label' from the result for citations and as input to searchTermoComRelacoes. "
            + "If NO_RESULTS: shorten the keyword (e.g. 'ferrugem asiática da soja' → 'ferrugem') and retry. "
            + "PARAM label: keyword or partial name (e.g. 'Ferrugem', 'Lagarta', 'MIP', 'Adubação Verde', 'Soja').")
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

    @Tool(description = "CONDITIONAL SECOND STEP: Retrieve an agronomic term WITH its full relationship map from Embrapa Agrotermos. "
            + "Returns: termo (id, label, definicao) + relacoes (Related Term, Broader Term, Narrower Term, Synonym) from Agrovoc/Thesagro. "
            + "Call ONLY when: user asks for a definition, subtypes, synonyms, or how concepts relate to each other. "
            + "SKIP when: user only needs the scientific/common name (searchTermoParcial result is sufficient). "
            + "PARAM label: the exact term name confirmed by searchTermoParcial (e.g. 'Ferrugem Asiática', 'Manejo Integrado de Pragas').")
    public String searchTermoComRelacoes(String label, ToolContext toolContext) {
        log.debug("AGROTERMOS termo com relações search — label: {}", label);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchTermoComRelacoes\"}");

        try {
            List<JsonNode> results = agroTermosClient.termoComRelacoes(label, MAX_RESULTS_RELACOES);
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
