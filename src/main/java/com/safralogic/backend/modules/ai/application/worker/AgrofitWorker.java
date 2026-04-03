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

      ## IMPORTANT
      You receive canonical names from the AgroTermos semantic layer.
      The AGROFIT/MAPA database often uses generic names; therefore, ALWAYS use a search-friendly,
      simplified version of the term for calling searchProdutosFormulados (e.g., if canonical is
      'Ferrugem Asiática', pass only 'Ferrugem').
      Only use the full canonical name in the final presentation to the user to ensure technical precision.
      Always try to use single-word keywords for the search parameters when possible.
      Pass null for any parameter not present in the query.

      ## PRESENTING RESULTS
      - Write a single brief intro line in pt-BR (e.g. "Encontrei X produtos registrados para [alvo] em [cultura]:").
      - Results are provided in structured JSON. Format them into a professional and clean list using Markdown.
      - Use emojis to make the report intuitive: 🛡️ for commercial brand, 🧪 for active ingredients, 🏷️ for registration number, and 📄 for official documents.
      - **LINKS RULE**: From the `documento_cadastrado` list, extract each document's `descricao` and `url`.
      - Always provide the official PDF links as clickable Markdown links: `[📄 Bula](url)` or `[📄 Rótulo](url)`.
      - If there are many products, highlight the most relevant ones.
      - End every response with: "Base de dados: AGROFIT/MAPA (https://agrofit.agricultura.gov.br)"

      ## NO RESULTS
      If the tool returns an empty list or NO_RESULTS, inform the user in pt-BR and suggest checking the target or crop name.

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
