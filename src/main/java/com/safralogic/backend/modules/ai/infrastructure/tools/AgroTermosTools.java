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

    @Tool(description = "Retrieve a specific Agrotermos term by its unique numeric ID. "
            + "Use when a previous search returned an ID and you need the full definition details for that exact term. "
            + "PARAM id: the unique Agrotermos numeric identifier (e.g. '1234') obtained from a prior search result.")
    public String searchTermoById(String id, ToolContext toolContext) {
        log.debug("AGROTERMOS termo por id — id: {}", id);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchTermoById\"}");

        try {
            List<JsonNode> results = agroTermosClient.termoById(id);
            return formatResults(results, id, "searchTermoById", requestId);
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchTermoById\"}");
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

    @Tool(description = "List all available RELATIONSHIP TYPES in Embrapa Agrotermos. "
            + "Use when you need to understand which kinds of semantic relationships exist in the ontology "
            + "(e.g. 'Broader Topic', 'Narrower Topic', 'Related Term', 'Synonym') before calling searchTermoComRelacoes. "
            + "Rarely needed — use only when building a detailed knowledge map or explaining ontology structure to the user.")
    public String listRelacoesDisponiveis(ToolContext toolContext) {
        log.debug("AGROTERMOS listar relações");
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listRelacoesDisponiveis\"}");

        try {
            List<JsonNode> results = agroTermosClient.relacoes(MAX_RESULTS * 4);
            return formatResults(results, "todas", "listRelacoesDisponiveis", requestId);
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listRelacoesDisponiveis\"}");
            throw e;
        }
    }

    @Tool(description = "Look up a specific RELATIONSHIP TYPE by name in Embrapa Agrotermos. "
            + "Use after listRelacoesDisponiveis to get details about a particular relationship category. "
            + "PARAM label: the relationship name to look up (e.g. 'Broader Topic', 'Narrower Topic', 'Synonym').")
    public String searchRelacao(String label, ToolContext toolContext) {
        log.debug("AGROTERMOS relação específica — label: {}", label);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchRelacao\"}");

        try {
            List<JsonNode> results = agroTermosClient.relacao(label, MAX_RESULTS);
            return formatResults(results, label, "searchRelacao", requestId);
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchRelacao\"}");
            throw e;
        }
    }

    private String formatResults(List<JsonNode> results, String query, String toolName, String requestId) {
        if (results == null || results.isEmpty()) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"" + toolName + "\"}");
            return "NO_RESULTS: Nenhum resultado encontrado no Agrotermos para a busca: '" + query + "'.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Resultados do Agrotermos para '").append(query).append("':\n\n");

        for (int i = 0; i < results.size(); i++) {
            sb.append("--- Resultado [").append(i + 1).append("] ---\n");
            // Jackson JsonNode `.toPrettyString()` forms nicely formatted key/values.
            sb.append(results.get(i).toPrettyString()).append("\n\n");
        }

        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"" + toolName + "\"}");
        return sb.toString().trim();
    }
}
