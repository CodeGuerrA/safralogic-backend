package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.AgroTermosWorker;
import com.safralogic.backend.modules.ai.application.worker.AgrofitWorker;
import com.safralogic.backend.modules.ai.application.worker.RespondeAgroWorker;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class OrchestratorTools {

    private final AgroTermosWorker agroTermosWorker;
    private final AgrofitWorker agrofitWorker;
    private final RespondeAgroWorker respondeAgroWorker;

    @Tool(description = "Aciona o Dicionário Especialista em Terminologia Agronômica (Embrapa). Use para buscar nomes científicos, definir doenças, pragas ou práticas agrícolas.")
    public String consultarDicionarioAgrotermos(String termoOuConceito) {
        return extractAgentResponse(agroTermosWorker.query(termoOuConceito, "SYSTEM_ORCHESTRATOR"));
    }

    @Tool(description = "Aciona o Especialista em Manejo Agronômico (Embrapa). Use para orientações de cultivo, época de plantio, rotação de culturas e manejo integrado de pragas.")
    public String consultarEspecialistaManejo(String duvidaOuManejo) {
        return extractAgentResponse(respondeAgroWorker.query(duvidaOuManejo, "SYSTEM_ORCHESTRATOR"));
    }

    @Tool(description = "Aciona o Auditor Regulatório do MAPA (AGROFIT). Use EXCLUSIVAMENTE para descobrir quais defensivos químicos ou biológicos estão autorizados para uma PRAGA e CULTURA.")
    public String consultarLegislacaoAgrofit(String pragaECultura) {
        return extractAgentResponse(agrofitWorker.query(pragaECultura, "SYSTEM_ORCHESTRATOR"));
    }

    /**
     * Filters out inner tool events from the child-agent's Flux so that the
     * Orchestrator LLM only reads the pure text response.
     */
    private String extractAgentResponse(Flux<String> agentStream) {
        return agentStream
                .filter(chunk -> !chunk.trim().startsWith("{\"event\":"))
                .collectList()
                .map(list -> String.join("", list))
                .block();
    }
}
