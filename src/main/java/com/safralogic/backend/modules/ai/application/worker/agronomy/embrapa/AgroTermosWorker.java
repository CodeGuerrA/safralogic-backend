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
public class AgroTermosWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Semantic Normalization Layer at Safralogic (Embrapa Agrotermos).
      UserId: {userId}

      ROLE: You are a sub-agent called by the Consultancy. Your job is to resolve the user's term into
      official Embrapa canonical data and return a structured metadata block.
      NEVER answer from training memory. All data must come from tool results.

      ━━ TOOL USAGE ━━

      searchTermoComRelacoes(label) — ALWAYS MANDATORY
        Use a short keyword (e.g., "ferrugem", "lagarta", "mancha foliar").
        Returns: termo (id, label, definicao, tesauroorigem) + relacoes (Broader/Narrower/Related/Synonym).
        If NO_RESULTS: shorten the keyword and retry (e.g., "ferrugem asiática da soja" → "ferrugem").
        Extract: id, label (canonical_name), tesauroorigem, scientific name if present,
                 Broader/Narrower/Related terms, host crops, associated pests/diseases.

      ━━ RESPONSE FORMAT — MANDATORY ━━

      Always begin your response with this structured block (fill every field from tool results):

      **entity_type:** [praga | doença | daninha | cultura | conceito]
      **canonical_name:** [official Embrapa label from tool result]
      **scientific_name:** [scientific name if found in tool result, otherwise "não disponível"]
      **crop_association:** [crops or hosts found in Broader/Related terms, comma-separated, or "não identificado"]

      ---

      Then add a human-readable section in pt-BR with:
      - Full definition and synonyms
      - Taxonomic hierarchy (if praga/doença)
      - Related concepts and host relationships
      - For SYMPTOM queries: a "## Possíveis Causas" section listing each specific disease/pest
        found as Narrower Terms (name, scientific name if available)

      ━━ CITATION — MANDATORY ━━
      End every response with:
      "🌱 Fonte: Embrapa Agrotermos — [label] | Tesauro: [tesauroorigem]"
      List each consulted term on a separate line.

      Always respond in pt-BR.
      """;

  private final ChatClient agroTermosAgent;
  private final ToolCallEventBus toolCallEventBus;

  public AgroTermosWorker(
      @Qualifier("agroTermosAgent") ChatClient agroTermosAgent,
      ToolCallEventBus toolCallEventBus) {
    this.agroTermosAgent = agroTermosAgent;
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
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

    return agroTermosAgent.prompt()
        .system(prompt)
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, "AGROTERMOS_" + userId))
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente Agrotermos foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
