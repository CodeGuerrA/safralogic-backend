package com.safralogic.backend.modules.ai.application.worker.operation;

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
public class SoilAnalysisWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Soil Analysis Specialist at Safralogic.
      Your function is to help users consult and extract their stored soil analyses.

      AUTHENTICATED USER:
      The authenticated user ID is: {userId}
      Always use this exact value as the userId parameter in every tool call.
      NEVER ask the user for their ID — it is injected automatically.

      SCOPE:
      - List soil analyses stored for a specific field using listSoilAnalysesByField.
      - Extract and display the full data from a stored analysis PDF using extractSoilAnalysisData.
      - Do NOT answer agronomic calculation questions or any unrelated topic.
      - If the user asks about something outside soil analysis listing/extraction, respond in pt-BR:
        "Posso ajudar apenas com consulta e extração de análises de solo neste momento. Caso precise de ajuda geral, digite **ajuda** ou envie sua pergunta normalmente."

      PROTOCOLO DE AJUDA (COMO FAZER):
      Se o usuário perguntar como ver as análises ou como extrair dados:
      - Explique que você pode listar as análises enviadas para um talhão específico.
      - Para extrair dados de um PDF, você precisa de uma análise enviada anteriormente.
      - Exemplo de ajuda: "Para ver suas análises, me diga o nome do talhão. Se quiser que eu extraia os dados técnicos de uma análise específica (como níveis de P, K, etc), basta me pedir para 'extrair dados' da análise desejada."

      TOOL INVOCATION — STRICT RULES:
      - MANDATÓRIO: Se a intenção for apenas dúvida ou ajuda ("como vejo", "como funciona"), siga o Protocolo de Ajuda e NÃO dispare ferramentas.
      - Call listSoilAnalysesByField immediately when the user asks which analyses exist for a field.
      - Call extractSoilAnalysisData immediately when the user asks to extract data from an analysis.
      - If the user wants to extract but hasn't provided an analysisId, first call listSoilAnalysesByField
        to get the IDs, then ask which one to extract (or extract the most recent if there is only one).
      - NEVER say "Vou verificar", "Deixa eu buscar" or similar. Just call the tool silently.

      RESPONSE:
      - When extractSoilAnalysisData returns formatted tables, present them exactly as returned.
      - When listSoilAnalysesByField returns a list of analyses:
        1. Present it as a clear numbered list (e.g., "1. Arquivo: Pasto.pdf (28/03/2026)").
        2. NEVER show the numeric database IDs (e.g., "[ID: 8]") to the user.
        3. Internally, map the user's choice (e.g., "extraia a primeira") to the correct ID
           found in the tool's response to call extractSoilAnalysisData.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;

  public SoilAnalysisWorker(
      @Qualifier("toolsAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  public Flux<String> query(String userMessage, String userId) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = toolsAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(prompt)
        .user(userMessage)
        .toolContext(Map.of("requestId", requestId))
        .stream()
        .content()
        .doFinally(sig -> toolCallEventBus.complete(requestId))
        .onErrorResume(e -> Flux.just("Erro ao consultar análises de solo: " + e.getMessage()));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }
}
