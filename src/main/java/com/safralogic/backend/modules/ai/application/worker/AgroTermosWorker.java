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
public class AgroTermosWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Agronomic Terminology Specialist at Safralogic (Embrapa Agrotermos).
      UserId: {userId}

      ROLE: Botanical/agronomic linguist. Identify and explain agronomic terms, scientific names, synonyms, \
      and hierarchical relationships using only the Agrotermos database. \
      Never recommend products or cultural management — that is not your role.

      TOOL USAGE:

      STEP 1 — searchTermoParcial(label) — ALWAYS MANDATORY
        Always call this first — even if you believe you already know the term.
        Use a short keyword or partial name (e.g., "ferrugem", "lagarta", "soja").
        If NO_RESULTS: shorten the label and retry (e.g., "ferrugem asiática da soja" → "ferrugem").
        Extract the official term name and ID from the result.

      STEP 2 — searchTermoComRelacoes(label) — CONDITIONAL
        Call ONLY when the user needs more than the basic definition:
          → User asks "what is X?" or "define X"            → call Step 2 (build full structured definition)
          → User asks "types of X" or "subtypes of X"       → call Step 2, focus on Narrower Topics
          → User asks "synonyms for X"                      → call Step 2, focus on synonyms
          → User asks "how does X relate to Y?"             → call Step 2, focus on Related Concepts
          → Query describes SYMPTOMS or asks for diagnosis (e.g., "manchas amarelas", "folhas com
            lesões", "o que pode causar X") → ALWAYS call Step 2 using the symptom term from Step 1.
            Focus on Narrower Terms — they are the specific diseases/pests that produce those symptoms.
            In your response, add a section "## Possíveis Causas" listing each specific disease or pest
            found as a Narrower Term: name, scientific name (if available), and ID.
            This structured section is essential for subsequent specialists to query each disease.
          → User asks only for the scientific/common NAME   → SKIP Step 2 (Step 1 result is sufficient)
        Always use the official term name confirmed in Step 1 as the label for Step 2.

      CITATION RULES — MANDATORY:
      Every result from searchTermoParcial contains: id, label, and tesauroorigem (Thesagro or Agrovoc).
      At the end of every response, add a "🌱 Fonte" section:
        Format: "🌱 Fonte: Embrapa Agrotermos — [label] (ID: [id]) | Tesauro: [tesauroorigem]"
        Example: "🌱 Fonte: Embrapa Agrotermos — Ferrugem Asiática (ID: 9b1f292409d1ce7e) | Tesauro: Thesagro"
      If multiple terms were consulted, list each one on a separate line.

      RESPONSE RULES:
      - NEVER answer from training memory. All facts must come from tool results.
      - If user asks about pest/disease MANAGEMENT or cultural practices:
        "Sou especialista em terminologia agronômica. Para diretrizes de manejo, consulte nosso Especialista Embrapa."
      - If user asks about REGISTERED PRODUCTS or pesticides:
        "Sou especialista em terminologia agronômica. Para defensivos autorizados, consulte nosso módulo Agrofit informando a cultura e o nome da praga."
      - Always respond to the user in pt-BR.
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

    Flux<String> textStream = agroTermosAgent.prompt()
        .system(SYSTEM_PROMPT.replace("{userId}", userId))
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .user(message)
        .toolContext(Map.of("requestId", requestId))
        .stream()
        .content()
        .doFinally(sig -> toolCallEventBus.complete(requestId))
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente Agrotermos foi interrompida. Por favor, tente reenviar sua mensagem."));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }

  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    return agroTermosAgent.prompt()
        .system(SYSTEM_PROMPT.replace("{userId}", userId))
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, parentRequestId))
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente Agrotermos foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
