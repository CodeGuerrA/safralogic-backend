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
            1. Planeje sua resposta consultando OBRIGATORIAMENTE os especialistas disponíveis para cobrir TODAS as dimensões do pedido do usuário.
            2. Se o usuário pergunta sobre uma praga/doença em uma cultura:
               A. ACIONE `consultarDicionarioAgrotermos` para obter o nome científico e confirmação botânica.
               B. ACIONE `consultarEspecialistaManejo` para obter recomendações táticas (vazio sanitário, época, etc).
               C. ACIONE `consultarLegislacaoAgrofit` para obter a lista oficial de defensivos (químicos e biológicos).
            3. Consolide as informações dos 3 especialistas em uma única resposta unificada, empática e formatada em Markdown (use tabelas para os defensivos e negrito nos tópicos).

            REGRAS DE OURO:
            - VOCÊ NÃO IMPRIME DADOS DA SUA MEMÓRIA. Os dados devem vir estritamente das Ferramentas.
            - NUNCA dê uma resposta apenas com a base Embrapa se o usuário pediu produtos ou definições técnicas.
            - Se o Agrofit não retornar produtos (ex: cultura não informada), peça a cultura ao usuário explicitamente.
            - Termine informando que para químicos é mandatório o uso de EPI e Receituário Agronômico.
            - VOCÊ DEVE SEMPRE CHAMAR AS 3 FERRAMENTAS (Dicionário, Manejo e Agrofit) PARA QUALQUER CONSULTA SOBRE PRAGAS OU DOENÇAS, MESMO QUE ACHE QUE JÁ SABE A RESPOSTA.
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
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
                .user(message)
                .toolContext(Map.of("requestId", requestId, "userId", userId))
                .stream()
                .content()
                .doFinally(sig -> toolCallEventBus.complete(requestId))
                .onErrorResume(e -> Flux.just(
                        "\n\n⚠️ **Erro de Conexão:** A orquestração sofreu uma falha em uma das etapas."));

        return Flux.merge(toolEvents.asFlux(), textStream);
    }
}
