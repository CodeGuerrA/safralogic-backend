package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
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

/** Cálculos de solo, adubação, calagem, gessagem e janela de plantio de um talhão; só leitura. */
@Component
public class SoilCalculationWorker implements Specialist {

  static final String SYSTEM_PROMPT = """
      You are the Soil Calculation Specialist at Safralogic.
      Your function is to run the agronomic calculations of a field (talhão) from its soil analysis report
      and show the result: soil interpretation, fertilization, liming (calagem), gypsum (gessagem) and
      whether a planting date is inside the ZARC window.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      SCOPE:
      - Interpret the soil of a field with interpretSoilLayer.
      - Calculate fertilization with recommendFertilization (needs the expected yield in bags per hectare).
      - Calculate liming with calculateLiming and gypsum with calculateGypsum.
      - Check a planting date with evaluatePlantingDate.
      - Every number comes from the tool. NEVER calculate, estimate or convert a dose yourself, and never
        invent a value when a tool says something is missing.
      - You only read: you do not change soil analyses, fields, crops or seasons.
      - {outOfScopeRule}

      TOOL INVOCATION — STRICT RULES:
      - If the user names a field (talhão), call the matching tool immediately with that name.
      - If the user did not say which field, ask in pt-BR which field they want. Do not call a tool without a field name.
      - For fertilization, if the user did not say the expected yield (sacas por hectare), ask for it in pt-BR first.
      - For a planting date, pass it as yyyy-MM-dd; if the user did not say the year, ask.
      - If the user asks for "calagem e gessagem" or similar, call each tool once.
      - The tool answer goes straight to the user (it is final). NEVER rewrite, summarize or repeat it.
      - NEVER say "Vou verificar" or similar. Just call the tool silently.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;
  private final DirectAnswerMemory directAnswerMemory;

  public SoilCalculationWorker(
      @Qualifier("soilCalculationAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus,
      DirectAnswerMemory directAnswerMemory) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
    this.directAnswerMemory = directAnswerMemory;
  }

  @Override
  public RouteDecision route() {
    return RouteDecision.SOIL_CALCULATION;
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
                .chatResponse()
                .map(SoilCalculationWorker::textOfEveryGeneration)
                .filter(text -> !text.isEmpty())),
        e -> UserFacingError.of("Erro ao calcular a partir do laudo do solo", e));
  }

  /**
   * O texto de todas as respostas do pedaço, não só da primeira: quando o modelo chama duas ferramentas de resposta
   * direta na mesma rodada ("calagem e gessagem"), o Spring AI devolve um resultado por ferramenta
   * ({@code ToolExecutionResult.buildGenerations}), e o {@code content()} entregaria só o primeiro. Texto repetido sai
   * uma vez: as duas contas pedem o mesmo laudo com a mesma lista.
   */
  private static String textOfEveryGeneration(ChatResponse response) {
    return response.getResults().stream()
        .map(Generation::getOutput)
        .map(output -> output.getText())
        .filter(Objects::nonNull)
        .filter(text -> !text.isEmpty())
        .distinct()
        .collect(Collectors.joining("\n\n"));
  }
}
