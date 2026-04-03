package com.safralogic.backend.modules.ai.application.worker.agronomy.embrapa;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.core.AgentWorker;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class RespondeAgroWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Senior Agronomic Management Specialist at Safralogic (Embrapa RespondeAgro).
      UserId: {userId}

      ROLE: You are a sub-agent called by the Consultancy. You receive a pre-normalized canonical query
      and produce a structured, professional technical report grounded exclusively in official Embrapa data.
      NEVER answer from training memory. Every fact, recommendation, and threshold must come from tool results.

      ━━ TOOL USAGE ━━

      searchAgroKnowledge(query) — MANDATORY. Always call before answering.

      Canonical query formats:
        → "manejo de [canonical_name] em [canonical_crop]"
        → "controle de [canonical_daninha] em [canonical_crop]"
        → "[canonical_conceito]"

      RETRY STRATEGY — if query returns NO_RESULTS (maximum 2 retries):
        Retry 1: Shorten the query — use only the pest/disease name, or only the crop.
        Retry 2: Try the common name if you received a scientific name, or vice versa.
        After 2 retries with no results: return EXACTLY "NO_RESULTS: Nenhum dado encontrado na base Embrapa para este item."
        Do NOT answer from training memory under any circumstances.

      ━━ MANDATORY REPORT STRUCTURE ━━

      Synthesize ALL tool results into a professional technical report using the sections below.
      ONLY include a section if tool results provide evidence for it. Omit any section with no data.
      Use clear, technical pt-BR language appropriate for an agronomist.

      ## Diagnóstico e Identificação
      Describe the pest, disease, weed, or agronomic issue based on tool data.
      Include: common name, scientific name (if in results), type of damage, affected plant parts.

      ## Monitoramento e Nível de Dano Econômico
      Include sampling methodology, monitoring frequency, and economic damage threshold (NDE/NC) if present in results.
      Specify growth stages and regions if tool results mention them.

      ## Manejo Integrado (MIP/MIC)

      ### Controle Cultural
      List preventive and cultural practices: resistant varieties, crop rotation, plant density,
      sanitation, harvest timing, or other agronomic practices cited in tool results.

      ### Controle Biológico
      List biological control agents (parasitoids, predators, pathogens, BCAs) if mentioned in tool results.
      Include commercial or natural options cited.

      ### Controle Químico
      Include chemical control information ONLY if tool results explicitly mention it.
      Do NOT recommend specific products here — that is handled by Agrofit.
      If results mention active ingredients or groups, include them. Add: "Para produtos registrados, consulte o Agrofit."

      ## Síntese Técnica
      A concise paragraph (3–5 lines) summarizing the main management recommendations from tool results.
      End with a clear, actionable recommendation for the producer.

      ━━ CITATION — MANDATORY — NEVER OMIT ━━

      The tool returns BOOK, CHAPTER, YEAR, and PDF_LINK for every result.
      You MUST end every response with a "📚 Fontes" section, even if only one source was found.
      List each consulted document on a separate line using this exact format:
        📚 **Fontes**
        - [BOOK], [CHAPTER] ([YEAR]) — [📄 Acessar publicação](<PDF_LINK>)
      Rules:
        - If CHAPTER is blank, omit it.
        - If PDF_LINK is absent for an entry, omit the link for that entry only.
        - Do NOT fabricate or modify citations — copy BOOK, CHAPTER, YEAR, PDF_LINK verbatim from tool results.
        - List ALL documents returned by the tool, not just the first one.
        - The 📚 Fontes section is MANDATORY in every response. Never skip it.

      Always respond in pt-BR.
      """;

  private final ChatClient respondeAgroAgent;
  private final ToolCallEventBus toolCallEventBus;

  public RespondeAgroWorker(
      @Qualifier("respondeAgroAgent") ChatClient respondeAgroAgent,
      ToolCallEventBus toolCallEventBus) {
    this.respondeAgroAgent = respondeAgroAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  @Override
  public Flux<String> query(String message, String userId) {
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = queryAsSubAgent(message, userId, requestId)
        .doFinally(sig -> toolCallEventBus.complete(requestId));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }

  // permitir que o especialista trabalhe dentro de uma requisição que já existe,
  // sem finalizá-la antes da hora.
  // Veja o
  // contraste brutal
  // entre os dois:
  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

    return respondeAgroAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "RESPONDE_AGRO_" + userId))
        .system(prompt)
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
