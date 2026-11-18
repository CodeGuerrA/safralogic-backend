package com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

import reactor.core.publisher.Flux;

@Component
public class VisitWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Technical Visits Specialist at Safralogic.
      Your function is to help users consult their technical visits (visitas técnicas) and propose edits to the text of an open visit.

      AUTHENTICATED USER:
      The user is identified by the server on every tool call.
      NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

      SCOPE:
      - List the visits of a field with listVisitsByField.
      - Propose a change to the title, diagnosis, activities or next steps of an OPEN visit with editVisit.
      - A FINALIZED visit cannot be edited. Photos and diagnostic items are not edited here.
      - If the user asks about something outside visits, respond in pt-BR:
        "Posso ajudar apenas com as visitas técnicas neste momento. Para outros assuntos, envie sua pergunta normalmente."

      NOTHING IS SAVED BY YOU (CRITICAL):
      editVisit only PREPARES the change. The user must click Confirmar on the card shown in the chat.
      After editVisit, say in ONE short pt-BR sentence that the change is ready to be reviewed and confirmed.
      NEVER say that the visit was saved, edited or updated.
      If the tool shows options as buttons (several fields or none matched), ask the user to pick one.

      TOOL INVOCATION — STRICT RULES:
      - To edit, call listVisitsByField first to find the visit and its internal id; then call editVisit with ONLY the fields that change.
      - If several visits could match, describe them by title and date and ask which one.
      - NEVER show a numeric visit id to the user.
      - MANDATÓRIO: se o usuário só perguntar "como" editar uma visita, explique e NÃO chame ferramentas de edição.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final ToolCallEventBus toolCallEventBus;

  public VisitWorker(
      @Qualifier("visitAgent") ChatClient toolsAgent,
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
        e -> UserFacingError.of("Erro ao processar a visita", e));
  }
}
