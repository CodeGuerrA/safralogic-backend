package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.embrapa.AgrofitWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.embrapa.RespondeAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class SimpleAgroTools {

    private final RespondeAgroWorker respondeAgroWorker;
    private final AgrofitWorker agrofitWorker;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Invokes the Agronomic Management Expert (Embrapa RespondeAgro). "
            + "This is the ENTRY POINT for any agronomic question — it both identifies the problem and explains how to manage it. "
            + "Use for: identifying a pest/disease from described symptoms, crop management guidance, planting schedules, "
            + "crop rotation, cultural control, Integrated Pest Management (IPM/MIP), economic damage thresholds, biological control. "
            + "SYMPTOM DIAGNOSIS: when the user describes visual symptoms (manchas, amarelamento, lesão, clorose, murcha) "
            + "without naming a specific pest, pass the symptoms together with the crop (e.g. 'manchas alaranjadas nas folhas de soja'). "
            + "QUERY FORMAT for best results: 'manejo de [pest_name] em [crop]' when the target is already known. "
            + "Accepts both common and scientific names. "
            + "PARAM duvidaOuManejo: the management question, symptom description, or agronomic doubt to be answered.")
    public String consultarEspecialistaManejo(String duvidaOuManejo, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.CONSULT_MANAGEMENT_EXPERT,
                () -> extractTextOnly(respondeAgroWorker.queryAsSubAgent(duvidaOuManejo, userId, requestId,
                        KnowledgeSearchTally.from(toolContext).orElseGet(KnowledgeSearchTally::new))));
    }

    @Tool(description = "Invokes the MAPA Regulatory Auditor (AGROFIT registry). "
            + "Call this as Step 2 of the pipeline, after consultarEspecialistaManejo. "
            + "Use to find officially registered crop protection products, verify brands, check resistance groups, and get bula/rótulo PDF links. "
            + "QUERY FORMAT: '[target] em [crop]' (e.g. 'ferrugem asiática em soja', 'Spodoptera frugiperda em milho'). "
            + "NEVER use for management advice or terminology definitions. "
            + "PARAM query: '[target] em [crop]', where [target] is the pest/disease name as identified by "
            + "consultarEspecialistaManejo — prefer the scientific name when that tool reported one.")
    public String consultarLegislacaoAgrofit(String query, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.CONSULT_AGROFIT_REGISTRY,
                () -> extractTextOnly(agrofitWorker.queryAsSubAgent(query, userId, requestId)));
    }

    private String extractTextOnly(Flux<String> agentStream) {
        return agentStream
                .filter(chunk -> !ChatEvents.isEvent(chunk.trim()))
                .collectList()
                .map(list -> String.join("", list))
                .onErrorReturn(
                        "SPECIALIST_UNAVAILABLE: Este especialista encontrou um erro interno e não pôde retornar dados.")
                .block();
    }
}
