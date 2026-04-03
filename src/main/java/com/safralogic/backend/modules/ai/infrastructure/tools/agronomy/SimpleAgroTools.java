package com.safralogic.backend.modules.ai.infrastructure.tools.agronomy;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.agronomy.embrapa.AgroTermosWorker;
import com.safralogic.backend.modules.ai.application.worker.agronomy.embrapa.AgrofitWorker;
import com.safralogic.backend.modules.ai.application.worker.agronomy.embrapa.RespondeAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class SimpleAgroTools {

    private final AgroTermosWorker agroTermosWorker;
    private final RespondeAgroWorker respondeAgroWorker;
    private final AgrofitWorker agrofitWorker;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Invokes the Agronomic Terminology Expert (Embrapa Agrotermos). "
            + "Use to: (1) look up scientific names, define agronomic terms, explain concepts of diseases, pests, weeds, or agricultural practices; "
            + "(2) SYMPTOM DIAGNOSIS: when the user describes visual symptoms (manchas, amarelamento, lesão, clorose, murcha) "
            + "without naming a specific pest, call with a short symptom keyword (e.g. 'mancha foliar', 'amarelamento') — "
            + "the specialist returns a '## Possíveis Causas' section listing specific diseases/pests found as Narrower Terms. "
            + "PARAM termoOuConceito: the term, short symptom keyword, or concept to be researched.")
    public String consultarDicionarioAgrotermos(String termoOuConceito, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        String result = extractTextOnly(agroTermosWorker.queryAsSubAgent(termoOuConceito, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarDicionarioAgrotermos\"}");
        return result;
    }

    @Tool(description = "Invokes the Agronomic Management Expert (Embrapa RespondeAgro). "
            + "Use for: crop management guidance, planting schedules, crop rotation, cultural control, "
            + "Integrated Pest Management (IPM/MIP), diagnosis of symptoms, economic damage thresholds, biological control. "
            + "QUERY FORMAT for best results: 'manejo de [pest_name] em [crop]' "
            + "Accepts both common and scientific names. "
            + "PARAM duvidaOuManejo: the management question, symptom description, or agronomic doubt to be answered.")
    public String consultarEspecialistaManejo(String duvidaOuManejo, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarEspecialistaManejo\"}");
        String result = extractTextOnly(respondeAgroWorker.queryAsSubAgent(duvidaOuManejo, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarEspecialistaManejo\"}");
        return result;
    }

    @Tool(description = "Invokes the MAPA Regulatory Auditor (AGROFIT registry). "
            + "ALWAYS call this as Step 3 of the pipeline — every consultancy report must include registered products. "
            + "Use to find officially registered crop protection products, verify brands, check resistance groups, and get bula/rótulo PDF links. "
            + "QUERY FORMAT: '[canonical_name] em [crop]' (e.g. 'ferrugem asiática em soja', 'Spodoptera frugiperda em milho'). "
            + "NEVER use for management advice or terminology definitions. "
            + "PARAM query: '[canonical_name] em [crop]' using the canonical name from consultarDicionarioAgrotermos.")
    public String consultarLegislacaoAgrofit(String query, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"consultarLegislacaoAgrofit\"}");
        String result = extractTextOnly(agrofitWorker.queryAsSubAgent(query, userId, requestId));
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"consultarLegislacaoAgrofit\"}");
        return result;
    }

    private String extractTextOnly(Flux<String> agentStream) {
        return agentStream
                .filter(chunk -> !chunk.trim().startsWith("{\"event\":"))
                .collectList()
                .map(list -> String.join("", list))
                .onErrorReturn(
                        "SPECIALIST_UNAVAILABLE: Este especialista encontrou um erro interno e não pôde retornar dados.")
                .block();
    }
}
