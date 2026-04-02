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
            + "Use to: (1) look up scientific names, define agronomic terms, explain concepts of diseases, pests, weeds, or agricultural practices; "
            + "(2) SYMPTOM DIAGNOSIS: when the user describes visual symptoms (manchas, amarelamento, lesão, clorose, murcha) "
            + "without naming a specific pest, call with the symptom description — the specialist returns a '## Possíveis Causas' "
            + "section listing specific diseases/pests found as Narrower Terms (name, scientific name, ID). "
            + "Extract each disease name from that section to then call consultarLegislacaoAgrofit for each confirmed disease. "
            + "PARAM termoOuConceito: the term, symptom description, or concept to be researched.")
    public String consultarDicionarioAgrotermos(String termoOuConceito, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = extractUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        String result = extractTextOnly(agroTermosWorker.queryAsSubAgent(termoOuConceito, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        return result;
    }

    @Tool(description = "Invokes the Agronomic Management Expert (Embrapa RespondeAgro). "
            + "Use for: crop management guidance, planting schedules, crop rotation, cultural control, "
            + "Integrated Pest Management (IPM/MIP), diagnosis of symptoms, economic damage thresholds, biological control. "
            + "Do NOT use for product registration or regulatory queries — use consultarLegislacaoAgrofit for that. "
            + "QUERY FORMAT for best results: 'manejo de [pest_name] em [crop]' "
            + "  e.g.: 'manejo de ferrugem asiática em soja', 'manejo de Spodoptera frugiperda em milho'. "
            + "Accepts both common and scientific names. "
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
            + "Use to find officially registered crop protection products, verify brands, check resistance groups, and get bula/rótulo PDF links. "
            + "QUERY PATTERNS this specialist understands: "
            + "  '[pest_name] na [crop]'                          -> standard pest/disease + crop lookup "
            + "  'weed_name na [crop]'                            -> weed/herbicide lookup (e.g. 'buva na soja', 'capim-amargoso no milho') "
            + "  'marca: [brand_name]'                            -> commercial brand verification, crop optional (e.g. 'marca: Roundup', 'marca: Priori Xtra') "
            + "  'ingrediente: [molecule_name]'                   -> active ingredient / FRAC/IRAC resistance group lookup (e.g. 'ingrediente: Glifosato') "
            + "  'fabricante: [company] para [pest] na [crop]'    -> manufacturer product filter (e.g. 'fabricante: Bayer para ferrugem na soja') "
            + "NEVER use for management advice or terminology definitions. "
            + "PARAM pragaECultura: describe the query using one of the patterns above.")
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
