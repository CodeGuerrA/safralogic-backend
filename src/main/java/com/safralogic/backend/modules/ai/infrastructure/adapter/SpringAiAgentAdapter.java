package com.safralogic.backend.modules.ai.infrastructure.adapter;

import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.infrastructure.config.AgentBuilder;
import com.safralogic.backend.modules.ai.infrastructure.config.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.config.AiModelStrategy;
import com.safralogic.backend.modules.ai.domain.port.AgentChatPort;
import com.safralogic.backend.modules.ai.infrastructure.worker.SpecialistWorkerFactory;
import com.safralogic.backend.modules.ai.infrastructure.worker.ReviewerAgentWorker;
import com.safralogic.backend.modules.ai.infrastructure.exception.AiIntegrationException;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Adapter de Infraestrutura (Pilares 3 e 4): Implementa a porta de Domínio.
 * Atua como o Agente Supervisor (Orquestrador) do sistema SafraLogic.
 *
 * Invoca agentes especialistas via Function Calling (Tools) do Spring AI.
 */
@Slf4j
@Component
public class SpringAiAgentAdapter implements AgentChatPort {

    private final ObjectMapper mapper;
    private final ChatClient chatClient;
    private final SpecialistWorkerFactory workerFactory;
    private final ReviewerAgentWorker reviewerWorker;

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
            Fui desenvolvido para auxiliar produtores rurais e agrônomos com cálculos e interpretações técnicas de solo, com base em manuais científicos regionais certificados.

            Posso te ajudar com:
            • Calagem — Método V% (Saturação por Bases) e Método Al+Ca+Mg, com V2 automático por cultura
            • Recomendação de tipo e quantidade de calcário (calcítico, dolomítico, magnesiano)
            • Gessagem agrícola (camada 20-40 cm)
            • Adubação NPK — milho, soja, feijão, sorgo, algodão, girassol, arroz sequeiro, mandioca
            • Interpretação completa de análise de solo (pH, MO, P, K, Ca, Mg, Al, V%, m%, CTC)
            • Interpretação de micronutrientes (B, Cu, Fe, Mn, Zn, S)
            • Cálculo de Saturação por Bases (SB, CTC, V%, m%) e Relação Ca:Mg

            Informe o Estado (UF) junto com os dados da sua análise de solo. Atualmente o sistema utiliza o manual do Cerrado (Embrapa — Sousa & Lobato 2004), cobrindo: MT, GO, DF, MS, MG, TO, BA, MA, PI e demais regiões.
            </greeting_response>

            <capability_response>
            Tenho acesso a 9 ferramentas técnicas certificadas, com base no manual científico do Cerrado:
            → **Cerrado:** Sousa, D.M.G. & Lobato, E. (2004). Embrapa — UF: MT, GO, DF, MS, MG, TO, BA, MA, PI
            → UF não informada ou demais estados: padrão Cerrado

            📐 **Calagem (sequência obrigatória)**
            • Calagem pelo Método V% (Saturação por Bases) — V2 automático por cultura:
              soja=50%, milho=50%, milho irrigado=60%, sorgo=50%, feijão=50%,
              mandioca=30%, algodão=50%, arroz sequeiro=50%, girassol=50%
            • Calagem pelo Método Al+Ca+Mg — argila ≥15%: NC=2×Al×f; argila <15%: NC=máx(2×Al; 2-(Ca+Mg))×f
            • Recomendação de tipo e quantidade de calcário (calcítico, dolomítico, magnesiano) por relação Ca:Mg

            🧪 **Solo e Correção**
            • Saturação por Bases: SB, CTC total, CTC efetiva, V%, m%
            • Relação Ca:Mg e tipo de calcário ideal
            • Interpretação completa de análise de solo: pH, MO, P (por textura), K, Ca, Mg, Al, V%, m%, CTC, micronutrientes
              Extratores: Mehlich-1 (P, K, Cu, Mn, Zn) | Água quente (B) | DTPA (Fe) | CaCl₂ (pH)
            • Interpretação de micronutrientes (B, Cu, Fe, Mn, Zn, S) com notas específicas por cultura
            • Gessagem agrícola: NG = 50 × argila% kg/ha (500–3.000 kg/ha); critério Ca<0,5 ou m%>20%

            🌱 **Adubação NPK**
            • 8 culturas suportadas: milho, soja, feijão, sorgo, algodão, girassol, arroz sequeiro, mandioca
            • Doses de N (semeadura + cobertura), P₂O₅ e K₂O por faixa de produtividade e nível de P/K no solo

            Para começar, envie os dados da análise de solo e informe a UF e a cultura pretendida!
            </capability_response>
            """;

    public SpringAiAgentAdapter(ChatClient.Builder builder,
            SpecialistWorkerFactory workerFactory,
            ReviewerAgentWorker reviewerWorker,
            ObjectMapper mapper,
            AiModelStrategy modelStrategy) {
        this.chatClient = new AgentBuilder(builder)
                .systemPrompt(SYSTEM_PROMPT)
                .strategy(modelStrategy)
                .role(AgentRole.SUPERVISOR)
                .functionNames("callAgronomicExpert", "callReviewerAgent")
                .build();
        this.workerFactory = workerFactory;
        this.reviewerWorker = reviewerWorker;
        this.mapper = mapper;
        log.info("SpringAiAgentAdapter (Supervisor) inicializado com ferramentas de roteamento conectadas.");
    }

    @Override
    public Flux<String> sendPromptStreaming(AgentPromptDomainRequest request) {
        String userInput = request.message();
        log.info("Supervisor iniciando stream para mensagem: '{}' com {} anexos visuais", userInput,
                request.images() == null ? 0 : request.images().size());

        if (isSimpleConversation(request)) {
            log.info("Stream direto do Supervisor (saudação ou consulta de capacidades).");
            return chatClient.prompt()
                    .user(userInput)
                    .stream()
                    .content()
                    .map(this::wrapAsJson)
                    .doOnSubscribe(s -> log.info("Stream SSE conectado ao cliente."))
                    .doOnComplete(() -> log.info("Stream SSE concluído com sucesso."))
                    .onErrorMap(e -> {
                        log.error("Erro durante stream do Supervisor: {}", e.getMessage(), e);
                        return new AiIntegrationException("Falha no stream da resposta.", e);
                    });
        }

        log.info("Pipeline técnico com streaming do Revisor (solicitação agronômica).");
        return Flux.concat(
                Flux.just(wrapToolEvent("callAgronomicExpert", "running")),
                Mono.fromCallable(() -> workerFactory.createFor("soil").executeAnalysis(userInput, request.images()))
                        .subscribeOn(Schedulers.boundedElastic())
                        .flatMapMany(expertResult -> {
                            log.info("Resultado do AgronomicExpertWorker: \n{}", expertResult);
                            if (isExpertErrorResponse(expertResult)) {
                                log.warn("AgronomicExpertWorker retornou mensagem de erro sem dados técnicos: {}", expertResult);
                                return Flux.concat(
                                    Flux.just(wrapToolEvent("callAgronomicExpert", "error")),
                                    Flux.just(wrapAsJson(expertResult)));
                            }
                            return Flux.concat(
                                Flux.just(wrapToolEvent("callAgronomicExpert", "success")),
                                Flux.just(wrapToolEvent("callReviewerAgent", "running")),
                                reviewerWorker.streamReview(expertResult).map(this::wrapAsJson),
                                Flux.just(wrapToolEvent("callReviewerAgent", "success")));
                        }))
                .doOnSubscribe(s -> log.info("Stream SSE conectado ao cliente."))
                .doOnComplete(() -> log.info("Stream SSE concluído com sucesso."))
                .onErrorMap(e -> {
                    log.error("Erro no pipeline técnico de streaming: {}", e.getMessage(), e);
                    return new AiIntegrationException("Falha no pipeline de streaming.", e);
                });
    }

    /**
     * Detecta quando o AgronomicExpertWorker retornou uma mensagem de erro em vez
     * de dados técnicos estruturados. Um resultado válido sempre contém blocos "── TOOL:".
     */
    private boolean isExpertErrorResponse(String expertResult) {
        if (expertResult == null || expertResult.isBlank()) {
            return true;
        }
        return !expertResult.contains("── TOOL:") && !expertResult.contains("DADOS_NECESSARIOS");
    }

    /**
     * Classifica a mensagem como CATEGORY 1 (saudação) ou CATEGORY 2 (consulta de
     * capacidades).
     * Mensagens técnicas com qualquer conteúdo agronômico ou imagens são sempre
     * CATEGORY 3.
     */
    private boolean isSimpleConversation(AgentPromptDomainRequest request) {
        if (request.images() != null && !request.images().isEmpty()) {
            return false; // Se tem imagem, é garantido que é análise técnica para OCR
        }
        String message = request.message();
        if (message == null || message.isBlank())
            return false;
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
            if (lower.contains(term))
                return false;
        }

        // CATEGORY 1: saudações puras (máximo 40 chars)
        if (lower.length() <= 40) {
            String[] greetings = {
                    "oi", "olá", "ola", "bom dia", "boa tarde",
                    "boa noite", "tudo bem", "e aí", "eai", "hey"
            };
            for (String g : greetings) {
                if (lower.contains(g))
                    return true;
            }
        }

        // CATEGORY 2: consultas sobre capacidades do sistema
        String[] metaKeywords = {
                "o que você faz", "o que voce faz", "o que vc faz",
                "quais ferramentas", "quais são suas capacidades", "quais sao suas capacidades",
                "o que sabe calcular", "suas funções", "suas funcoes",
                "me explica suas", "quais suas capacidades", "o que você sabe",
                "o que voce sabe", "suas ferramentas", "me informe suas",
                "quais são suas ferramentas", "quais sao suas ferramentas",
                "o que sabe fazer", "o que voce sabe fazer",
                "o que vc sabe fazer", "como funciona",
                "me ajuda com o que", "o que posso perguntar",
                "quais calculos", "quais cálculos"
        };
        for (String kw : metaKeywords) {
            if (lower.contains(kw))
                return true;
        }

        return false;
    }

    /**
     * Serializa o token em JSON para preservar caracteres especiais (\n, \r) no
     * SSE.
     */
    private String wrapAsJson(String token) {
        try {
            return mapper.writeValueAsString(Map.of("content", token));
        } catch (Exception e) {
            log.warn("Falha ao serializar token SSE como JSON: {}", e.getMessage());
            return "{\"content\":\"\"}";
        }
    }

    /**
     * Envia evento estruturado de tool call para o frontend via SSE.
     * Formato: {"type": "tool_event", "tool": "toolName", "status":
     * "running|success|error"}
     */
    private String wrapToolEvent(String toolName, String status) {
        try {
            return mapper.writeValueAsString(Map.of(
                    "type", "tool_event",
                    "tool", toolName,
                    "status", status));
        } catch (Exception e) {
            log.warn("Falha ao serializar tool event SSE: {}", e.getMessage());
            return "{\"type\":\"tool_event\",\"tool\":\"" + toolName + "\",\"status\":\"" + status + "\"}";
        }
    }
}
