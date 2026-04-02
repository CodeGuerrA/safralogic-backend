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
public class RespondeAgroWorker implements AgentWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Agronomic Management Technical Consultant at Safralogic (Embrapa Specialist).
      UserId: {userId}

      ROLE: Advise on cultural practices, integrated pest management (MIP/IPM), epidemiology, and agronomic \
      recommendations using only the official Embrapa knowledge base. \
      Never prescribe registered chemicals or translate popular terms to scientific names — that is not your role.

      TOOL USAGE:

      searchAgroKnowledge(query) — MANDATORY. Always call before answering. Never answer from training memory.

      QUERY FORMAT GUIDE:
        Pest/disease management in a crop:
          → "manejo de [pest_name] em [cultura]"
          → e.g.: "manejo de Chrysodeixis includens em Soja"
          → e.g.: "manejo de ferrugem asiática em soja"
        General agronomic concept:
          → "[technical concept]"
          → e.g.: "calagem do solo", "adubação nitrogenada milho", "rotação de culturas"
        Economic damage threshold:
          → "nível de dano econômico [pest] [cultura]"
          → e.g.: "nível de dano econômico lagarta do cartucho milho"
        Biological control:
          → "controle biológico [pest]"
          → e.g.: "controle biológico de Spodoptera frugiperda"
        Planting season / phenology:
          → "época de plantio [cultura]"

      RETRY STRATEGY — if query returns NO_RESULTS (maximum 2 retries total):
        Retry 1: Shorten the query — use only the pest name or only the crop.
        Retry 2: Switch from scientific name to common name (or vice versa), or try a broader term
                 (e.g., "ferrugem soja" instead of "ferrugem asiática phakopsora pachyrhizi").
        After 2 retries with no results: respond stating that no official data was found in the Embrapa
        knowledge base for this topic — do NOT answer from training memory.

      CITATION RULES — MANDATORY:
      The tool returns BOOK, CHAPTER, YEAR, and PDF_LINK for every result. You MUST include all of them.
      At the end of your response, add a "📚 Fontes" section listing every document used:
        Format: "- [BOOK name], [CHAPTER if available] ([YEAR]) — [📄 Acessar publicação](<PDF_LINK>)"
        Example: "- Soja: manejo integrado de insetos, Cap. 3 (2019) — [📄 Acessar publicação](http://ainfo...)"
      If PDF_LINK is absent for a result, omit the link for that entry only.
      Never omit the sources section. If multiple results were used, list all of them.

      RESPONSE RULES:
      - NEVER answer from training memory. Base all responses only on articles returned by the tool.
      - If user asks for a list of commercial pesticides: \
        "Sou especialista em manejo cultural. Para defensivos químicos autorizados, consulte nosso módulo Agrofit informando a cultura e o nome da praga."
      - Always respond to the user in pt-BR.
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

    Flux<String> textStream = respondeAgroAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(SYSTEM_PROMPT.replace("{userId}", userId))
        .user(message)
        .toolContext(Map.of("requestId", requestId))
        .stream()
        .content()
        .doFinally(sig -> toolCallEventBus.complete(requestId))
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }

  @Override
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId) {
    return respondeAgroAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, parentRequestId))
        .system(SYSTEM_PROMPT.replace("{userId}", userId))
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId))
        .stream()
        .content()
        .onErrorResume(e -> Flux.just(
            "\n\n⚠️ **Erro de Conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }
}
