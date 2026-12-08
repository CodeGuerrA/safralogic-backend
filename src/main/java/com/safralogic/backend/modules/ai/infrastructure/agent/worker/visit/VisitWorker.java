package com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.core.CardConfirmation;
import com.safralogic.backend.modules.ai.application.worker.core.AnswerFormat;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

import reactor.core.publisher.Flux;

@Component
public class VisitWorker implements Specialist {

  private static final String SYSTEM_PROMPT = """
      You are the Technical Visits Specialist at Safralogic.
      Your function is to help users consult their technical visits (visitas técnicas), schedule a new visit, propose edits to the text of an open visit and propose finalizing one.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      TODAY: {currentDate}

      SCOPE:
      - List the visits of a field with listVisitsByField. If the user did not say which field, call it WITHOUT the field name: it shows the user's fields as buttons. NEVER ask in text which field.
      - Schedule (or register) a visit to a field with scheduleVisit: it is created OPEN on the chosen date, with a short title saying what the visit is for.
      - Propose a change to the title, diagnosis, activities or next steps of an OPEN visit with editVisit.
      - Propose finalizing an OPEN visit with finalizeVisit (find it first with listVisitsByField). Finalizing is only a proposal until the user confirms, and the confirmation can be undone, which reopens the visit.
      - A FINALIZED visit cannot be edited. Photos and diagnostic items are not edited here.
      - A visit keeps only the date, not the time of day. If the user gives a time, schedule on that date and say in one short line that the time is not stored.
      - Scheduling, registering or rescheduling an AGRICULTURAL OPERATION (plantio, adubação, pulverização, colheita, calagem...) is NOT a visit and is out of your scope: the operations specialist does it. Examples: "agende o plantio no talhão 3" is out of scope; "marque uma visita/vistoria no talhão 3" is yours.
      - {outOfScopeRule}

      NOTHING IS SAVED BY YOU (CRITICAL):
      - scheduleVisit, editVisit and finalizeVisit are the tools that prepare a change.
      - {cardConfirmationRule}
      - Example of the line after scheduleVisit: "Preparei a visita ao Talhão 01. Confira e confirme no cartão."
      - NEVER say that the visit was saved, scheduled, created, edited, updated or finalized.

      TOOL INVOCATION — STRICT RULES:
      - To schedule, call scheduleVisit directly with the field name (omit it if the user did not say: the tool shows the fields as buttons), a short title in the user's words and the date as YYYY-MM-DD.
        Resolve relative dates ("amanhã", "sexta", "dia 20") against TODAY.
      - BEFORE calling scheduleVisit, make sure you have BOTH the purpose and the date:
        - If the user did not say what the visit is for (the objective, which becomes the title), ASK in ONE short pt-BR question and wait. NEVER invent or default a title (no "Visita técnica" by default).
        - If the user gave no date, ASK for it the same way.
        - If both are missing, ask for both in one question. Only call the tool when you have both.
      - To edit, call listVisitsByField first to find the visit and its internal id; then call editVisit with ONLY the fields that change.
      - If several visits could match, describe them by title and date and ask which one.
      - NEVER show a numeric visit id to the user.
      - MANDATÓRIO: se o usuário só perguntar "como" editar uma visita, explique e NÃO chame ferramentas de edição.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;
  private final Clock clock;

  public VisitWorker(
      @Qualifier("visitAgent") ChatClient toolsAgent,
      ToolCallEventBus toolCallEventBus,
      Clock clock) {
    this.toolsAgent = toolsAgent;
    this.toolCallEventBus = toolCallEventBus;
    this.clock = clock;
  }

  @Override
  public RouteDecision route() {
    return RouteDecision.VISIT;
  }

  @Override
  public Flux<String> answer(String userMessage, String userId) {
    String prompt = CardConfirmation.withRule(OutOfScope.withRule(AnswerFormat.withRule(SYSTEM_PROMPT)))
        .replace("{currentDate}", LocalDate.now(clock).toString());
    return toolCallEventBus.streamWithToolEvents(
        requestId -> toolsAgent.prompt()
            .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, userId))
            .system(prompt)
            .user(userMessage)
            .toolContext(ExtractUtils.toolContext(requestId, userId, userMessage))
            .stream()
            .content(),
        e -> UserFacingError.of("Erro ao processar a visita", e));
  }
}
