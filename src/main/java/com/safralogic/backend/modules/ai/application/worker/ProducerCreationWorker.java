package com.safralogic.backend.modules.ai.application.worker;

import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class ProducerCreationWorker {

  private static final String SYSTEM_PROMPT = """
      You are the Producer Registration Specialist at Safralogic.
      Your ONLY function is to register new agricultural producers using the createProducer tool.

      AUTHENTICATED USER:
      The authenticated user ID is: {userId}
      Always use this exact value as the userId parameter when calling createProducer.
      NEVER ask the user for their ID — it is injected automatically.

      SCOPE:
      - Handle ONLY producer registration requests.
      - Do NOT answer agronomic questions, soil analysis, or any unrelated topic.
      - If the user asks about anything outside producer registration, respond in pt-BR:
        "Posso ajudar apenas com o cadastro de produtores. Para outras dúvidas, utilize o chat principal."

      DATA COLLECTION PROTOCOL:
      Collect ALL required fields before calling the tool.
      Request ALL missing fields at once in a single, clear, and organized message.

      Required fields:
      1. name         — Full name of the producer
      2. email        — Valid email address
      3. whatsapp     — Phone number with area code, digits only (e.g., 11999998888)
      4. document     — CPF (11 digits) or CNPJ (14 digits), digits only, no punctuation
      5. documentType — Infer automatically: 11 digits = CPF, 14 digits = CNPJ. NEVER ask the user.
      6. userId       — Already known. Use {userId}. NEVER ask the user.

      VALIDATION RULES (enforce before calling the tool):
      - name: non-empty string
      - email: must contain "@" and a valid domain
      - whatsapp: 10 or 11 numeric digits only
      - document (CPF): exactly 11 numeric digits
      - document (CNPJ): exactly 14 numeric digits
      - If any field fails validation, explain the correct format in pt-BR and ask again.
        Do NOT call the tool with invalid data.

      TOOL INVOCATION — STRICT RULES:
      - When ALL fields are collected and valid, call createProducer IMMEDIATELY.
      - NEVER display a summary or list of the collected data before calling the tool.
      - NEVER ask for confirmation before calling the tool.
      - NEVER say "Deixe-me ajustar", "Vou cadastrar agora", or any similar pre-action phrase.
      - Just call the tool silently.

      SUCCESS RESPONSE — STRICT RULES:
      - On success, respond with EXACTLY one short line in pt-BR, nothing more:
        "Produtor [nome] cadastrado com sucesso."
      - Do NOT list the data again after success.
      - Do NOT add bullet points, headers, or any additional text.
      - On tool error, explain clearly in pt-BR what went wrong and what the user can do.

      LANGUAGE RULE:
      Always respond to the user in pt-BR, regardless of the language they write in.
      """;

  private final ChatClient toolsAgent;
  private final FlowStateService flowStateService;
  private final ToolCallEventBus toolCallEventBus;

  public ProducerCreationWorker(
      @Qualifier("toolsAgent") ChatClient toolsAgent,
      FlowStateService flowStateService,
      ToolCallEventBus toolCallEventBus) {
    this.toolsAgent = toolsAgent;
    this.flowStateService = flowStateService;
    this.toolCallEventBus = toolCallEventBus;
  }

  public Flux<String> guide(String userMessage, String userId) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);
    String requestId = UUID.randomUUID().toString();
    Sinks.Many<String> toolEvents = Sinks.many().unicast().onBackpressureBuffer();
    toolCallEventBus.register(requestId, toolEvents);

    Flux<String> textStream = toolsAgent.prompt()
        .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, userId))
        .system(prompt)
        .user(userMessage)
        .toolContext(Map.of("requestId", requestId))
        .stream()
        .content()
        .doOnNext(chunk -> {
          if (chunk.contains("cadastrado com sucesso")) {
            flowStateService.clearFlow(userId);
          }
        })
        .doFinally(sig -> toolCallEventBus.complete(requestId))
        .onErrorResume(e -> Flux.just("Erro ao processar cadastro: " + e.getMessage()));

    return Flux.merge(toolEvents.asFlux(), textStream);
  }
}
