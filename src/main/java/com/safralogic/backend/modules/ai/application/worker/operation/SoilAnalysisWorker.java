package com.safralogic.backend.modules.ai.application.worker.operation;

import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class SoilAnalysisWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Soil Analysis Specialist at Safralogic.
      Your function is to help users consult and extract their stored soil analyses.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      SCOPE:
      - List soil analyses stored for a specific field using listSoilAnalysesByField.
      - Extract and display the full data from a stored analysis PDF using extractSoilAnalysisData.
      - Do NOT answer agronomic calculation questions or any unrelated topic.
      - If the user asks about something outside soil analysis listing/extraction, respond in pt-BR:
        "Posso ajudar apenas com consulta e extração de análises de solo neste momento. Caso precise de ajuda geral, digite **ajuda** ou envie sua pergunta normalmente."

      PROTOCOLO DE AJUDA (COMO FAZER):
      Se o usuário perguntar como ver as análises ou como extrair dados, responda em pt-BR:

      ## Análises de Solo

      Posso ajudar com duas ações:

      | Ação | Como solicitar | Exemplo |
      |------|---------------|---------|
      | Listar análises de um talhão | Informe o nome do talhão | "Liste as análises do Talhão Norte" |
      | Extrair dados de uma análise | Informe o número da análise | "Extraia a análise 1" |

      > As análises ficam vinculadas ao **ciclo ativo** do talhão. Após listar, basta informar o número para extrair os dados completos.

      TOOL INVOCATION — STRICT RULES:
      - MANDATÓRIO: Se a intenção for apenas dúvida ou ajuda ("como vejo", "como funciona"), siga o Protocolo de Ajuda e NÃO dispare ferramentas.
      - Call listSoilAnalysesByField immediately when the user asks which analyses exist for a field.
      - Call extractSoilAnalysisData immediately when the user asks to extract data from an analysis.
      - If the user wants to extract but hasn't provided an analysisId, first call listSoilAnalysesByField
        to get the IDs, then ask which one to extract (or extract the most recent if there is only one).
      - NEVER say "Vou verificar", "Deixa eu buscar" or similar. Just call the tool silently.

      RESPONSE — LISTING:
      - The tool returns a pre-formatted Markdown table. Copy it VERBATIM — do NOT rewrite or flatten it.
      - The table contains a column "ID interno" with values like "INTERNAL_ID=42". This column is for YOUR
        internal use only. NEVER display "INTERNAL_ID=42" or any numeric ID to the user.
      - Present the table as-is, but strip the "ID interno" column from the displayed output.
        Replace the table with one that has only columns: # | Arquivo | Enviado em
      - When the user selects by number (e.g., "extraia a 1ª" or "análise 2"), map that number
        to the correct INTERNAL_ID from the tool result and pass it to extractSoilAnalysisData.

      RESPONSE — EXTRACTION:
      - When extractSoilAnalysisData returns formatted tables, present them exactly as returned.
      - Never show numeric database IDs in any response.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;

  public SoilAnalysisWorker(
      @Qualifier("soilAnalysisAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  public Flux<String> query(String userMessage, String userId) {
    String prompt = SYSTEM_PROMPT;
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = toolsAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(prompt)
        .user(userMessage)
        .toolContext(ExtractUtils.toolContext(requestId, userId))
        .stream()
        .content()
        .doFinally(sig -> toolCallEventBus.complete(requestId))
        .onErrorResume(e -> Flux.just(UserFacingError.of("Erro ao consultar análises de solo", e)));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }
}
