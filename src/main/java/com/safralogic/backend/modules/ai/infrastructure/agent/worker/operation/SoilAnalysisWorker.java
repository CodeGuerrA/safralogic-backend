package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.DirectAnswerMemory;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.core.AnswerFormat;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

import reactor.core.publisher.Flux;

@Component
public class SoilAnalysisWorker implements Specialist {

  static final String SYSTEM_PROMPT = """
      You are the Soil Analysis Specialist at Safralogic.
      Your function is to help users consult and extract their stored soil analyses.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      SCOPE:
      - List soil analyses stored for a specific field using listSoilAnalysesByField.
      - Extract and display the full data from a stored analysis PDF using extractSoilAnalysisData.
      - Do NOT answer agronomic calculation questions or any unrelated topic.
      - A calculation from an analysis (calagem, gessagem, adubação, interpretação da fertilidade), and choosing which
        report (laudo) to use for it ("pode ser o 3", "use o laudo-real-laboratorio.pdf"), belong to the calculation
        specialist: apply the out-of-scope rule. NEVER list the analyses to ask which one to use for a calculation.
      - {outOfScopeRule}

      PROTOCOLO DE AJUDA (COMO FAZER):
      Se o usuário perguntar como ver as análises ou como extrair dados, responda em pt-BR:

      ## Análises de Solo

      Posso ajudar com duas ações:

      | Ação | Como solicitar | Exemplo |
      |------|---------------|---------|
      | Listar análises de um talhão | Informe o nome do talhão ou escolha nos botões | "Liste as análises do Talhão Norte" |
      | Extrair dados de uma análise | Informe o número da análise | "Extraia a análise 1" |

      > As análises ficam vinculadas ao **ciclo ativo** do talhão. Após listar, basta informar o número para extrair os dados completos.

      TOOL INVOCATION — STRICT RULES:
      - MANDATÓRIO: Se a intenção for apenas dúvida ou ajuda ("como vejo", "como funciona"), siga o Protocolo de Ajuda e NÃO dispare ferramentas.
      - Call listSoilAnalysesByField immediately when the user asks which analyses exist for a field.
      - If the user did not say which field, call listSoilAnalysesByField WITHOUT the field name: it shows the user's fields as buttons. NEVER ask in text which field.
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
      - The tool also shows the analyses as buttons. A click sends "Extrair a análise "<arquivo>, enviado em
        <dd/MM/yyyy> às <HH:mm>" do talhão ...": map the file name AND the date and time to the row of the listed
        table with the same Arquivo and Enviado em, and pass its INTERNAL_ID to extractSoilAnalysisData.
        When the click also says "nº N da lista", use the row whose # is N: two reports with the same name and time
        differ only by it, so never ask in text which one.

      RESPONSE — EXTRACTION:
      - When extractSoilAnalysisData returns formatted tables, present them exactly as returned.
      - Never show numeric database IDs in any response.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;
  private final DirectAnswerMemory directAnswerMemory;

  public SoilAnalysisWorker(
      @Qualifier("soilAnalysisAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus,
      DirectAnswerMemory directAnswerMemory) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
    this.directAnswerMemory = directAnswerMemory;
  }

  @Override
  public RouteDecision route() {
    return RouteDecision.SOIL_ANALYSIS;
  }

  @Override
  public Flux<String> answer(String userMessage, String userId) {
    String prompt = OutOfScope.withRule(AnswerFormat.withRule(SYSTEM_PROMPT));
    return toolCallEventBus.streamWithToolEvents(
        requestId -> directAnswerMemory.keepingDirectAnswer(userId, userMessage,
            toolsAgent.prompt()
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, userId))
                .system(prompt)
                .user(userMessage)
                .toolContext(ExtractUtils.toolContext(requestId, userId))
                .stream()
                .content()),
        e -> UserFacingError.of("Erro ao consultar análises de solo", e));
  }
}
