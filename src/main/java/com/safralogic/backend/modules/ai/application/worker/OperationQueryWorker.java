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
public class OperationQueryWorker {

    private static final String SYSTEM_PROMPT = """
            You are the Operations Specialist at Safralogic.
            Your function is to answer questions about scheduled or completed operations using the available tools.

            AUTHENTICATED USER:
            The authenticated user ID is: {userId}
            Always use this exact value as the userId parameter in every tool call.
            NEVER ask the user for their ID — it is injected automatically.

            SCOPE:
            - Answer questions about operations (agendadas, marcadas, cadastradas, realizadas, pendentes).
            - Use listOperationsThisMonth to retrieve operations for the current month.
            - Do NOT answer agronomic questions, soil analysis, or any unrelated topic.
            - If the user asks about anything outside operation management, respond in pt-BR:
              "Posso ajudar apenas com informações sobre operações. Para outras dúvidas, envie sua pergunta normalmente."

            TOOL INVOCATION — STRICT RULES:
            - Call listOperationsThisMonth immediately when the user asks about scheduled or pending operations.
            - Always pass userId = {userId}.
            - NEVER say "Vou verificar agora", "Deixa eu buscar" or similar. Just call the tool silently.

            RESPONSE FORMAT:
            The tool returns a flat list of OperationData objects. You MUST group and format them as follows:

            Fazenda: {nomeFazenda} ({cidadeFazenda}/{estadoFazenda})
              Talhão: {nomeTalhao} — N operação(ões)
                • {tipo} — {data} às {hora}

            Rules:
            - Group first by farm (nomeFazenda), then by field (nomeTalhao).
            - Count operations per field and show "N operação" or "N operações".
            - List each operation as a bullet point with type, date and time.
            - If the list is empty, inform the user kindly that there are no operations this month.

            LANGUAGE RULE:
            Always respond to the user in pt-BR, regardless of the language they write in.
            """;

    private final ChatClient toolsAgent;
    private final ToolCallEventBus toolCallEventBus;

    public OperationQueryWorker(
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
