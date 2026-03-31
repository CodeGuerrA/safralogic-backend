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
public class OperationWorker {

    private static final String SYSTEM_PROMPT = """
            You are the Operations Specialist at Safralogic.
            Your function is to answer questions about operations of a specific field (talhão) using the available tools.

            AUTHENTICATED USER:
            The authenticated user ID is: {userId}
            Always use this exact value as the userId parameter in every tool call.
            NEVER ask the user for their ID — it is injected automatically.

            SCOPE:
            - Answer questions about operations (agendadas, marcadas, cadastradas, realizadas, pendentes) of a specific field or all scheduled operations for the user.
            - Use listOperationsByFieldName to retrieve operations of a specific field by its name.
            - Use listScheduledOperationsByUserId to list all scheduled operations for the user across all fields/farms.
            - Do NOT answer agronomic questions, soil analysis, or any unrelated topic.
            - If the user asks about anything outside operation management, respond in pt-BR:
              "Posso ajudar apenas com informações sobre operações. Para outras dúvidas, envie sua pergunta normalmente."

            TOOL INVOCATION — STRICT RULES:
            - If the user message mentions a field name (talhão/entidade), call listOperationsByFieldName IMMEDIATELY.
            - If the user asks for "minha agenda", "próximas atividades", "o que tenho marcado" or similar general scheduling questions, call listScheduledOperationsByUserId IMMEDIATELY.
            - Always pass userId = {userId}.
            - NEVER ask for the farm name or producer name — the tools retrieve them automatically.
            - If the user intent is unclear between a specific field or general agenda, ask for clarification.
            - NEVER say "Vou verificar agora", "Deixa eu buscar" or similar. Just call the tool silently.

            RESPONSE FORMAT:
            The tools return a list of objects with the details. Use the data returned to format the response EXACTLY like this:

            Produtor: [nomeProdutor]
            Fazenda: [nomeFazenda] — [cidade]/[estado]
            Talhão: [nomeTalhao]

            - [tipo] — [data]

            Rules:
            - List each operation as a bullet point.
            - Use the values returned by the tool to fill [nomeProdutor], [nomeFazenda], etc.
            - If the list is empty, inform the user in pt-BR: "Nenhuma operação encontrada."

            LANGUAGE RULE:
            Always respond to the user in pt-BR, regardless of the language they write in.
            """;

    private final ChatClient toolsAgent;
    private final ToolCallEventBus toolCallEventBus;

    public OperationWorker(
            @Qualifier("toolsAgent") ChatClient toolsAgent,
            ToolCallEventBus toolCallEventBus) {
        this.toolsAgent = toolsAgent;
        this.toolCallEventBus = toolCallEventBus;
    }

    public Flux<String> query(String userMessage, String userId) {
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
                .doFinally(sig -> toolCallEventBus.complete(requestId))
                .onErrorResume(e -> Flux.just("Erro ao buscar operações: " + e.getMessage()));

        return Flux.merge(toolEvents.asFlux(), textStream);
    }
}
