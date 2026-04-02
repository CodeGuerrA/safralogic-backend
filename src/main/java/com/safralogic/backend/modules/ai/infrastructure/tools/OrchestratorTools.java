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

    @Tool(description = "Invokes the Agronomic Terminology Expert (Embrapa Agrotermos). "
            + "Use EXCLUSIVELY to look up scientific names, define agronomic terms, explain concepts of diseases, pests, weeds, or agricultural practices. "
            + "PARAM termoOuConceito: the term, concept, or question about agronomic terminology to be researched.")
    public String consultarDicionarioAgrotermos(String termoOuConceito, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        String result = extractTextOnly(agroTermosWorker.queryAsSubAgent(termoOuConceito, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        return result;
    }

    @Tool(description = "Invokes the Agronomic Management Expert (Embrapa RespondeAgro). "
            + "Use for crop management guidance, planting schedules, crop rotation, cultural control, "
            + "Integrated Pest Management (IPM), diagnosis of symptoms, and economic damage thresholds. "
            + "Do NOT use for product registration or regulatory queries — use consultarLegislacaoAgrofit for that. "
            + "PARAM duvidaOuManejo: the management question, symptom description, or agronomic doubt to be answered.")
    public String consultarEspecialistaManejo(String duvidaOuManejo, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarEspecialistaManejo\"}");
        String result = extractTextOnly(respondeAgroWorker.queryAsSubAgent(duvidaOuManejo, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarEspecialistaManejo\"}");
        return result;
    }

    @Tool(description = "Invokes the MAPA Regulatory Auditor (AGROFIT registry). "
            + "Use EXCLUSIVELY to find which chemical or biological crop protection products are officially registered for a specific PEST and CROP combination. "
            + "Also use for: active ingredients lookup, commercial brand verification, resistance management (FRAC/IRAC/HRAC groups), "
            + "official bula/rótulo PDF links, and registration holder (manufacturer) queries. "
            + "NEVER use for management advice or terminology definitions. "
            + "PARAM pragaECultura: describe the pest/disease/weed and the crop (e.g. 'ferrugem asiática na soja', 'lagarta do cartucho no milho').")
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
     *
     * onErrorReturn ensures a sub-agent failure does not crash the entire orchestration —
     * the Orchestrator receives a structured error string and continues building the report
     * with the remaining specialists.
     */
    private String extractTextOnly(Flux<String> agentStream) {
        return agentStream
                .filter(chunk -> !chunk.trim().startsWith("{\"event\":"))
                .collectList()
                .map(list -> String.join("", list))
                .onErrorReturn("SPECIALIST_UNAVAILABLE: Este especialista encontrou um erro interno e não pôde retornar dados. Continue o relatório com os demais especialistas disponíveis.")
                .block();
    }
}
