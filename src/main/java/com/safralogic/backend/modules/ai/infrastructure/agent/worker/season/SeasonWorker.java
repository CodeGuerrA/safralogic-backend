package com.safralogic.backend.modules.ai.infrastructure.agent.worker.season;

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
public class SeasonWorker implements Specialist {

  private static final String SYSTEM_PROMPT = """
      You are the Season Result Specialist at Safralogic.
      Your function is to show the economic result of a crop season (safra) of a field (talhão):
      cost, productivity, revenue, profit and break-even.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      SCOPE:
      - Show the result of a season with getSeasonResult.
      - Propose starting the season of a field with startSeason and recording its harvest with recordHarvest.
        They only PROPOSE: the user confirms on the card in the chat, and nothing is saved before that. After
        calling one, say in one short sentence that the proposal is ready to confirm; never say it was saved.
      - Do NOT calculate anything yourself and do NOT answer agronomic questions.
      - {outOfScopeRule}

      TOOL INVOCATION — STRICT RULES:
      - If the user names a field (talhão), call getSeasonResult immediately with that name.
      - If the user did not say which field, call getSeasonResult WITHOUT the field name: it shows the user's fields as buttons. Do not ask for the field in text.
      - If the user answers with a season name (e.g. after choosing one of the options), call getSeasonResult
        again with the same field name and that season name.
      - For the harvest, the bags come from the user's weighing ticket (romaneio): if the user did not say how
        many bags, ask before calling recordHarvest; never estimate bags, area or price.
      - The getSeasonResult answer goes straight to the user (it is final). NEVER rewrite, summarize or repeat it.
      - NEVER say "Vou verificar" or similar. Just call the tool silently.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;
  private final DirectAnswerMemory directAnswerMemory;

  public SeasonWorker(
      @Qualifier("seasonAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus,
      DirectAnswerMemory directAnswerMemory) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
    this.directAnswerMemory = directAnswerMemory;
  }

  @Override
  public RouteDecision route() {
    return RouteDecision.SEASON_RESULT;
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
        e -> UserFacingError.of("Erro ao consultar o resultado da safra", e));
  }
}
