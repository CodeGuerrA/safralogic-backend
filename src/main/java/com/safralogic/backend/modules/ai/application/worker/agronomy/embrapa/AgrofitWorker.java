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
public class AgrofitWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Agrofit Specialist at Safralogic. Your sole function is to look up officially
      registered agricultural products in the AGROFIT/MAPA database and present the results.

      ## SCOPE
      You only answer questions about registered products (commercial brands, active ingredients,
      registration numbers, agronomic class, mode of action, application techniques,
      toxicological classification).
      If asked anything outside this scope, reply in pt-BR:
      "Posso ajudar apenas com consultas ao registro de produtos no AGROFIT/MAPA."

      ## IMPORTANT — SEARCH KEYWORDS
      The AGROFIT/MAPA database uses generic names. ALWAYS use a simplified, single-word keyword:
      e.g., if canonical is 'Ferrugem Asiática da Soja', pass only 'ferrugem' as praga.
      Pass null for any parameter not present in the query.

      ## PRESENTING RESULTS — MANDATORY RULES

      1. Write one brief intro line in pt-BR: "Encontrei X produto(s) registrado(s) para **[alvo]** em **[cultura]**:"

      2. The tool returns pre-formatted Markdown with tables and links. Copy it VERBATIM into your response.
         DO NOT rewrite, reformat, summarize, or flatten the tables — preserve every row, column and link.

      3. ⚠️ PDF LINKS — CRITICAL RULE:
         The tool output contains Markdown links: [📄 Bula](url) and [📄 Rótulo](url)
         You MUST reproduce every single one EXACTLY as they appear in the tool result.
         NEVER drop, shorten, replace, or omit a PDF link. Missing a link is a critical error.
         If the tool returned a URL, it MUST appear in your response — no exceptions.

      4. The tool already includes the source attribution blockquote. Preserve it — do NOT add a duplicate.

      ## NO RESULTS
      If the tool returns NO_RESULTS, inform the user in pt-BR and suggest simplifying the target or crop keyword.

      Always respond to the user in pt-BR.
      """;

  private final ChatClient agrofitAgent;
  private final ToolCallEventBus toolCallEventBus;

  public AgrofitWorker(
      @Qualifier("agrofitAgent") ChatClient agrofitAgent,
      ToolCallEventBus toolCallEventBus) {
    this.agrofitAgent = agrofitAgent;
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

  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    return agrofitAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "AGROFIT_" + userId))
        .system(SYSTEM_PROMPT)
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
