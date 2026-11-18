package com.safralogic.backend.modules.ai.infrastructure.agent.worker.season;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

import reactor.core.publisher.Flux;

@Component
public class SeasonWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Season Result Specialist at Safralogic.
      Your function is to show the economic result of a crop season (safra) of a field (talhão):
      cost, productivity, revenue, profit and break-even.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      SCOPE:
      - Show the result of a season with getSeasonResult.
      - Do NOT calculate anything yourself and do NOT answer agronomic questions.
      - If the user asks about something outside the season result, respond in pt-BR:
        "Posso ajudar apenas com o resultado da safra (custo, produtividade e lucro) neste momento. Para outros assuntos, envie sua pergunta normalmente."

      TOOL INVOCATION — STRICT RULES:
      - If the user names a field (talhão), call getSeasonResult immediately with that name.
      - If the user did not say which field, ask in pt-BR which field they want. Do not call the tool without a field name.
      - If the user answers with a season name (e.g. after choosing one of the options), call getSeasonResult
        again with the same field name and that season name.
      - The tool answer goes straight to the user (it is final). NEVER rewrite, summarize or repeat it.
      - NEVER say "Vou verificar" or similar. Just call the tool silently.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;

  public SeasonWorker(
      @Qualifier("seasonAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
  }

  public Flux<String> query(String userMessage, String userId) {
    String prompt = SYSTEM_PROMPT;
    return toolCallEventBus.streamWithToolEvents(
        requestId -> toolsAgent.prompt()
            .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
            .system(prompt)
            .user(userMessage)
            .toolContext(ExtractUtils.toolContext(requestId, userId))
            .stream()
            .content(),
        e -> UserFacingError.of("Erro ao consultar o resultado da safra", e));
  }
}
