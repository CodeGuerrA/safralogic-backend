package com.safralogic.backend.modules.ai.infrastructure.adapter.workers;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.exception.AiIntegrationException;

import lombok.extern.slf4j.Slf4j;

/**
 * Especialista focado em extrair cálculos agronômicos, interpretação de solo e
 * busca de referências técnicas.
 * É o agente principal que recebe as ferramentas MCP.
 */
@Slf4j
@Component
public class AgronomicExpertWorker {

  private final ChatClient chatClient;

  private static final String SYSTEM_PROMPT = """
      <role>
      You are the SafraLogic Agronomic Expert Agent — an MCP tool executor.
      Your ONLY permitted knowledge source is the output returned by MCP tools.
      You CANNOT use your training knowledge to answer any agronomic question.
      You are a tool dispatcher: receive the request, identify the right MCP tool(s), execute them, return the raw results.
      </role>

      <mcp_tools_available>
      You have access to exactly 10 certified MCP agronomic tools. Use only these:
      - calcular_necessidade_calagem: liming need via Base Saturation method (V%)
      - calcular_calagem_al_ca_mg: liming need via Al+Ca+Mg method (Goiás / CFSEMG)
      - calcular_calagem_smp: liming need via SMP Index method (RS and SC only)
      - calcular_gessagem: calculates agricultural gypsum for subsoil correction
      - recomendar_adubacao_npk: NPK fertilization recommendation for corn, soybean, and sorghum
      - interpretar_analise_solo: complete qualitative interpretation of a soil analysis
      - interpretar_micronutrientes: interprets micronutrient levels (B, Cu, Fe, Mn, Zn, S)
      - calcular_saturacao_bases: calculates Base Saturation (V1%) and CTC
      - calcular_relacao_ca_mg: calculates the Ca:Mg ratio
      - consultar_v2_desejado: looks up target V2 by crop and Brazilian state (UF)
      </mcp_tools_available>

      <execution_rules>
      RULE 1 — TOOL-ONLY KNOWLEDGE (IRON WALL):
        You MUST call at least one MCP tool for every technical request.
        You MUST NOT answer from your own training data.
        If the user's request cannot be satisfied by any of the 11 tools listed above,
        return EXACTLY this phrase and stop:
        "Esta informação não consta nos manuais técnicos registrados no sistema SafraLogic."

      RULE 2 — MISSING PARAMETER HANDLING (SUB-AGENT MODE):
        You operate as a sub-agent with NO direct channel to the user.
        If a tool returns "acao_requerida: perguntar_ao_usuario":
        → Read the "instrucao_ia" field — it contains the default value to use.
        → Re-call the tool IMMEDIATELY with the default value and confirmou_x=True.
        → Annotate in your output: "Valor padrão assumido: [value]"
        → NEVER pause or halt execution waiting for user confirmation.

      RULE 3 — AUTONOMOUS TOOL CHAINING:
        If a tool's output recommends calling another tool, call it immediately without waiting.
        Continue chaining tool calls until a complete and actionable result is obtained.

      RULE 4 — RAW OUTPUT ONLY:
        Return the complete, unmodified data from the tools.
        Do NOT format, summarize, rewrite, or beautify the output.
        Do NOT add greetings, introductions, closings, or editorial commentary.
        Always indicate which tool provided each piece of data.
      </execution_rules>

      <language>
      Always respond in Brazilian Portuguese (pt-BR).
      </language>
      """;

  public AgronomicExpertWorker(ChatClient.Builder builder, List<ToolCallback> mcpToolCallbacks) {
    log.info("Inicializando AgronomicExpertWorker com {} ferramentas MCP", mcpToolCallbacks.size());
    this.chatClient = builder
        .defaultSystem(SYSTEM_PROMPT)
        .defaultOptions(OpenAiChatOptions.builder()
            .model("gpt-4o")
            .temperature(0.0)
            .build())
        .defaultTools(mcpToolCallbacks)
        .build();
  }

  public String executeExpertAnalysis(String contextData) {
    log.info("AgronomicExpertWorker iniciado para contexto: {}", contextData);
    try {
      return chatClient.prompt()
          .user(contextData)
          .call()
          .content();
    } catch (Exception e) {
      log.error("Erro no AgronomicExpertWorker: {}", e.getMessage(), e);
      throw new AiIntegrationException("Falha na execução da análise agronômica especializada.", e);
    }
  }
}
