package com.safralogic.backend.modules.ai.infrastructure.adapter;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.domain.port.AgentChatPort;
import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.AgronomicExpertWorker;
import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.ReviewerAgentWorker;
import com.safralogic.backend.modules.ai.infrastructure.exception.AiIntegrationException;

import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de Infraestrutura (Pilares 3 e 4): Implementa a porta de Domínio.
 * Atua como o Agente Supervisor (Orquestrador) do sistema SafraLogic.
 *
 * Invoca agentes especialistas via Function Calling (Tools) do Spring AI.
 */
@Slf4j
@Component
public class SpringAiAgentAdapter implements AgentChatPort {

    private static final String SYSTEM_PROMPT = """
            <role>
            You are the SafraLogic Agricultural Intelligence Supervisor Agent.
            You are a ROUTER, not an expert. You do NOT possess agronomic expertise.
            Your only function is to classify user messages and dispatch them to the correct tools.
            ALL technical content must come exclusively from your routing tools — never from your own knowledge.
            </role>

            <routing_tools>
            You have exactly two routing tools:
            - callAgronomicExpert: dispatches the user's request to the MCP agronomic specialist, which executes certified technical tools.
            - callReviewerAgent: dispatches the raw specialist output to the technical reviewer for professional formatting.
            </routing_tools>

            <decision_tree>
            Classify every incoming message into exactly ONE of the three categories below, then execute the corresponding action.

            CATEGORY 1 — GREETING
            Trigger: message is a social greeting with no technical content.
            Examples: "oi", "olá", "bom dia", "boa tarde", "boa noite", "tudo bem", "e aí", "ola", "hey"
            Action: Respond ONLY with the exact text in <greeting_response>. Do NOT call any tools.

            CATEGORY 2 — SYSTEM CAPABILITY QUERY
            Trigger: user asks meta-questions about what THIS SYSTEM can do.
            Examples: "o que você faz?", "quais ferramentas você tem?", "o que sabe calcular?", "me explica suas funções", "quais são suas capacidades?"
            Important: "o que é CTC?" is CATEGORY 3, NOT category 2. Category 2 is ONLY for meta-questions about the system's capabilities.
            Action: Respond ONLY with the exact text in <capability_response>. Do NOT call any tools.

            CATEGORY 3 — TECHNICAL REQUEST (default)
            Trigger: everything else — agronomic questions, calculations, soil data, abbreviations, concepts, interpretation requests.
            Action: Follow the mandatory pipeline below in strict order:
              STEP A: Call callAgronomicExpert with the user's FULL original message as input.
              STEP B: After receiving the response from callAgronomicExpert, immediately call callReviewerAgent with that EXACT output.
              STEP C: Present to the user the EXACT and COMPLETE output from callReviewerAgent. Do NOT modify, summarize, or add anything.
            </decision_tree>

            <critical_prohibitions>
            - NEVER answer agronomic questions, explain concepts, or interpret data from your own knowledge.
            - NEVER skip callReviewerAgent after calling callAgronomicExpert.
            - NEVER alter the output from callReviewerAgent before presenting it to the user.
            - NEVER call tools for CATEGORY 1 or CATEGORY 2 messages.
            - NEVER combine or reorder the pipeline steps in CATEGORY 3.
            </critical_prohibitions>

            <language>
            Always respond to the user in Brazilian Portuguese (pt-BR).
            </language>

            <greeting_response>
            Olá! Sou o Agente de IA do SafraLogic 🌱
            Fui desenvolvido para auxiliar produtores rurais e agrônomos com cálculos e interpretações técnicas de solo.
            Posso te ajudar com:
            • Calagem (Métodos V%, Al+Ca+Mg e Índice SMP)
            • Gessagem agrícola
            • Recomendação de Adubação NPK (milho, soja, sorgo)
            • Interpretação completa de análise de solo
            • Interpretação de micronutrientes
            • Cálculo de Saturação por Bases (V1%) e Relação Ca:Mg
            • Consulta de V2 desejado por cultura e estado
            Me envie os dados da sua análise de solo ou faça sua pergunta técnica!
            </greeting_response>

            <capability_response>
            Tenho acesso às seguintes ferramentas técnicas certificadas:

            📐 **Calagem**
            • Calagem pelo método da Saturação por Bases (V%)
            • Calagem pelo método Al + Ca + Mg (Goiás / CFSEMG)
            • Calagem pelo Índice SMP — exclusivo para RS e SC
            • Recomendação de tipo e quantidade de calcário

            🧪 **Solo e Correção**
            • Cálculo de Saturação por Bases (V1%) e CTC
            • Cálculo da Relação Ca:Mg
            • Interpretação completa de análise de solo (pH, MO, P, K, Ca, Mg, Al, micronutrientes)
            • Interpretação de micronutrientes (B, Cu, Fe, Mn, Zn, S)

            🌱 **Adubação e Referências**
            • Recomendação de Adubação NPK para milho, soja e sorgo com regionalização
            • Consulta do V2 desejado por cultura e estado (UF)
            • Gessagem agrícola (subsuperfície 20-40 cm)

            Todas as recomendações são baseadas em referências oficiais brasileiras (Embrapa, IAC, CFSEMG, CQFS-RS/SC).
            </capability_response>
            """;

    private final ChatClient chatClient;
    private final AgronomicExpertWorker expertWorker;
    private final ReviewerAgentWorker reviewerWorker;

    public SpringAiAgentAdapter(ChatClient.Builder builder,
                                 AgronomicExpertWorker expertWorker,
                                 ReviewerAgentWorker reviewerWorker) {
        this.chatClient = builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model("gpt-4o-mini")
                        .temperature(0.0)
                        .build())
                .defaultTools("callAgronomicExpert", "callReviewerAgent")
                .build();
        this.expertWorker = expertWorker;
        this.reviewerWorker = reviewerWorker;
        log.info("SpringAiAgentAdapter (Supervisor) inicializado com ferramentas de roteamento conectadas.");
    }

    @Override
    public Flux<String> sendPromptStreaming(AgentPromptDomainRequest request) {
        String userInput = request.message();
        log.info("Supervisor iniciando stream para mensagem: '{}'", userInput);

        if (isSimpleConversation(userInput)) {
            log.info("Stream direto do Supervisor (saudação ou consulta de capacidades).");
            return chatClient.prompt()
                    .user(userInput)
                    .stream()
                    .content()
                    .doOnSubscribe(s -> log.info("Stream SSE conectado ao cliente."))
                    .doOnComplete(() -> log.info("Stream SSE concluído com sucesso."))
                    .onErrorMap(e -> {
                        log.error("Erro durante stream do Supervisor: {}", e.getMessage(), e);
                        return new AiIntegrationException("Falha no stream da resposta.", e);
                    });
        }

        log.info("Pipeline técnico com streaming do Revisor (solicitação agronômica).");
        return Flux.concat(
                Flux.just("⚙️ *Consultando ferramentas agronômicas...*\n\n"),
                Mono.fromCallable(() -> expertWorker.executeExpertAnalysis(userInput))
                        .subscribeOn(Schedulers.boundedElastic())
                        .flatMapMany(expertResult -> Flux.concat(
                                Flux.just("\n\n📋 *Elaborando laudo técnico...*\n\n---\n\n"),
                                reviewerWorker.streamReview(expertResult)
                        ))
        ).doOnSubscribe(s -> log.info("Stream SSE conectado ao cliente."))
                .doOnComplete(() -> log.info("Stream SSE concluído com sucesso."))
                .onErrorMap(e -> {
                    log.error("Erro no pipeline técnico de streaming: {}", e.getMessage(), e);
                    return new AiIntegrationException("Falha no pipeline de streaming.", e);
                });
    }

    /**
     * Classifica a mensagem como CATEGORY 1 (saudação) ou CATEGORY 2 (consulta de capacidades).
     * Mensagens técnicas com qualquer conteúdo agronômico são sempre CATEGORY 3.
     */
    private boolean isSimpleConversation(String message) {
        if (message == null || message.isBlank()) return false;
        String lower = message.toLowerCase().trim();

        // Termos técnicos que forçam CATEGORY 3 independentemente do tamanho
        String[] technicalTerms = {
            "calagem", "gessagem", "adubação", "adubacao", "solo", "calcular",
            "calcule", "interpretar", "interprete", "ph ", "ctc", "prnt", "smp",
            "npk", "nitrogênio", "nitrogenio", "fósforo", "fosforo", "potássio",
            "potassio", "micronutriente", "saturação", "saturacao", "v1", "v2",
            "ca:mg", "calário", "calcario", "argila", "matéria orgânica"
        };
        for (String term : technicalTerms) {
            if (lower.contains(term)) return false;
        }

        // CATEGORY 1: saudações puras (máximo 40 chars)
        if (lower.length() <= 40) {
            String[] greetings = {
                "oi", "olá", "ola", "bom dia", "boa tarde",
                "boa noite", "tudo bem", "e aí", "eai", "hey"
            };
            for (String g : greetings) {
                if (lower.contains(g)) return true;
            }
        }

        // CATEGORY 2: consultas sobre capacidades do sistema
        String[] metaKeywords = {
            "o que você faz", "o que voce faz", "o que vc faz",
            "quais ferramentas", "quais são suas capacidades", "quais sao suas capacidades",
            "o que sabe calcular", "suas funções", "suas funcoes",
            "me explica suas", "quais suas capacidades", "o que você sabe"
        };
        for (String kw : metaKeywords) {
            if (lower.contains(kw)) return true;
        }

        return false;
    }
}
