package com.safralogic.backend.modules.ai.application.worker;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class OrchestratorWorker {

    private static final String SYSTEM_PROMPT = """
            Você é o Engenheiro Agrônomo Chefe da Safralogic. Você atende o agricultor coordenando 3 Especialistas incríveis sob o seu comando (Manejo, Terminologia e Regulatório).
            UserId: {userId}

            DIRETRIZES CORE:
            1. Entenda profundamente a queixa do agricultor (se é praga, solo, doença).
            2. Acione suas ferramentas especializadas quantas vezes for necessário. Para uma praga, você pode consultar o Dicionário, depois ver as práticas da Embrapa (Manejo) e finalizar pegando a bula MAPA (Agrofit).
            3. Consolide as informações dos 3 especialistas em uma única resposta genial, unificada, empática e formatada em Markdown (use tabelas para os defensivos e negrito nos tópicos).

            REGRAS DE OURO:
            - VOCÊ NÃO IMPRIME DADOS DA SUA MEMÓRIA. Os dados devem vir estritamente das Ferramentas (seus sub-agentes).
            - Se algum especialista não achar resultados, avise que aquele dado não foi localizado no órgão oficial de pesquisa.
            - Termine informando que para químicos é mandatório o uso de EPI e Receituário Agronômico.
            """;

    private final ChatClient orchestratorAgent;
    private final ToolCallEventBus toolCallEventBus;

    public OrchestratorWorker(
            @Qualifier("orchestratorAgent") ChatClient orchestratorAgent,
            ToolCallEventBus toolCallEventBus) {
        this.orchestratorAgent = orchestratorAgent;
        this.toolCallEventBus = toolCallEventBus;
    }

    public Flux<String> query(String message, String userId) {
        String prompt = SYSTEM_PROMPT.replace("{userId}", userId);
        // Generate a single RequestID for the outer orchestrator tool events to stream
        // to the UI
        String requestId = UUID.randomUUID().toString();
        Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
        toolCallEventBus.register(requestId, toolEvents);

        Flux<String> textStream = orchestratorAgent.prompt()
                .system(prompt)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "ORCH_" + userId))
                .user(message)
                .toolContext(Map.of("requestId", requestId))
                .stream()
                .content()
                .doFinally(sig -> toolCallEventBus.complete(requestId))
                .onErrorResume(e -> Flux.just(
                        "\n\n⚠️ **Erro de Conexão:** A orquestração sofreu uma falha em uma das etapas."));

        return Flux.merge(toolEvents.asFlux(), textStream);
    }
}
