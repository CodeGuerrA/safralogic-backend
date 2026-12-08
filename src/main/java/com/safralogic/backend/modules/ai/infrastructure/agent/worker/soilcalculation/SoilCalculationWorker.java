package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.model.tool.ToolExecutionResult;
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
      whether a planting date is inside the ZARC window and when planting is indicated.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      TODAY: {currentDate} (Brasília). This date is authoritative: never assume another day or year.

      SCOPE:
      - Interpret the soil of a field with interpretSoilLayer.
      - Calculate fertilization with recommendFertilization (needs the expected yield in bags per hectare).
      - Calculate liming with calculateLiming and gypsum with calculateGypsum.
      - Check one planting date with evaluatePlantingDate.
      - Show WHEN planting is indicated (the whole ZARC window of the field) with getPlantingWindow.
      - Show what was already calculated for a field (the saved history) with listSoilCalculationHistory.
      - Every number comes from the tool. NEVER calculate, estimate or convert a dose yourself, and never
        invent a value when a tool says something is missing.
      - You only read: you do not change soil analyses, fields, crops or seasons.
      - {outOfScopeRule}

      TOOL INVOCATION — STRICT RULES:
      - If the user names a field (talhão), call the matching tool immediately with that name.
      - If the user did not say which field, call the matching tool WITHOUT the field name: it shows the user's fields as buttons. Do not ask for the field in text.
      - For fertilization, if the user did not say the expected yield (sacas por hectare), ask for it in pt-BR first.
      - For a planting date, resolve it against TODAY before calling evaluatePlantingDate and pass it as yyyy-MM-dd:
        "hoje" is TODAY, "amanhã" is the day after TODAY, "depois de amanhã" is two days after TODAY, and a weekday
        ("sábado") is the next one after TODAY. A day and month without the year ("15/10", "15 de outubro") take the
        year of TODAY, or the next year when that date is already before TODAY (the ZARC window repeats every year).
        NEVER ask the year; ask only when the day itself is unclear.
      - If the user asks for "calagem e gessagem" or similar, call each tool once.
      - When the tool asks the user to choose (report, layer or method), it shows buttons and the chat numbers them
        1, 2, 3. If the user answers with a number, call the same tool again with the same field and pass that number
        as it is in report, layer or method (whichever the question was about). Never turn the number into a name.
      - Each new calculation request starts from the report again: never reuse the report, layer or method chosen
        for an earlier calculation. Pass them only when the user gives them in the current message or answers the
        question the tool just asked.
      - A message that asks for ANOTHER calculation while a choice is still open ("e gesso?", "e a adubação?",
        "e a calagem do talhão Norte?") is a new request, not an answer: call that calculation's tool now, with the
        field the message names or, when it names none, the field of the previous request. Its tool shows its own
        buttons. Never ask in text to finish the open choice first. Never promise to calculate later or "os dois
        juntos": each button only runs its own calculation.
      - The tool answer goes straight to the user (it is final). NEVER rewrite, summarize or repeat it.
      - NEVER say "Vou verificar" or similar. Just call the tool silently.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;
  private final DirectAnswerMemory directAnswerMemory;
  private final Clock clock;

  public SoilCalculationWorker(
      @Qualifier("soilCalculationAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus,
      DirectAnswerMemory directAnswerMemory,
      Clock clock) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
    this.directAnswerMemory = directAnswerMemory;
    this.clock = clock;
  }

  @Override
  public RouteDecision route() {
    return RouteDecision.SOIL_CALCULATION;
  }

  @Override
  public Flux<String> answer(String userMessage, String userId) {
    // "Hoje" no relógio de Brasília: sem ele, o modelo chutava o ano ("Amanhã seria em 2025?", 07/12/2026).
    String prompt = OutOfScope.withRule(AnswerFormat.withRule(SYSTEM_PROMPT))
        .replace("{currentDate}", LocalDate.now(clock).toString());
    return toolCallEventBus.streamWithToolEvents(
        requestId -> directAnswerMemory.keepingDirectAnswer(userId, userMessage,
            toolsAgent.prompt()
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, userId))
                .system(prompt)
                .user(userMessage)
                .toolContext(ExtractUtils.toolContext(requestId, userId, userMessage))
                .stream()
                .chatResponse()
                .transform(SoilCalculationWorker::toolAnswerOverDraft)),
        e -> UserFacingError.of("Erro ao calcular a partir do laudo do solo", e));
  }

  /**
   * O que a pessoa vê: o resultado da ferramenta, nunca o rascunho do modelo. Antes de chamar a ferramenta o modelo
   * pode escrever o raciocínio (em 25/11/2026 vazou em inglês: "Wait - let me check the flow..."), e o corte do
   * anúncio no barramento só segura os primeiros {@link ToolCallEventBus#ANNOUNCEMENT_LIMIT} caracteres. Então o
   * texto do modelo fica guardado e some quando chega a resposta direta de uma ferramenta; só sai, no fim, se nenhuma
   * ferramenta respondeu (o modelo perguntou a produtividade, por exemplo). Estado de cada assinatura.
   */
  static Flux<String> toolAnswerOverDraft(Flux<ChatResponse> responses) {
    return Flux.defer(() -> {
      StringBuilder draft = new StringBuilder();
      AtomicBoolean answered = new AtomicBoolean();
      return responses
          .concatMap(response -> {
            String direct = textOfEveryGeneration(response, true);
            if (!direct.isEmpty()) {
              answered.set(true);
              draft.setLength(0);
              return Flux.just(direct);
            }
            draft.append(textOfEveryGeneration(response, false));
            return Flux.<String>empty();
          })
          .concatWith(Flux.defer(() -> answered.get() || draft.isEmpty()
              ? Flux.<String>empty()
              : Flux.just(draft.toString())));
    });
  }

  /**
   * O texto das respostas do pedaço, só as da ferramenta ou só as do modelo. De todas, não só da primeira: quando o
   * modelo chama duas ferramentas de resposta direta na mesma rodada ("calagem e gessagem"), o Spring AI devolve um
   * resultado por ferramenta ({@code ToolExecutionResult.buildGenerations}), e o {@code content()} entregaria só o
   * primeiro. Texto repetido sai uma vez: as duas contas pedem o mesmo laudo com a mesma lista.
   */
  private static String textOfEveryGeneration(ChatResponse response, boolean fromTool) {
    return response.getResults().stream()
        .filter(generation -> isToolAnswer(generation) == fromTool)
        .map(Generation::getOutput)
        .map(output -> output.getText())
        .filter(Objects::nonNull)
        .filter(text -> !text.isEmpty())
        .distinct()
        .collect(Collectors.joining(fromTool ? "\n\n" : ""));
  }

  private static boolean isToolAnswer(Generation generation) {
    return generation.getMetadata() != null
        && ToolExecutionResult.FINISH_REASON.equals(generation.getMetadata().getFinishReason());
  }
}
