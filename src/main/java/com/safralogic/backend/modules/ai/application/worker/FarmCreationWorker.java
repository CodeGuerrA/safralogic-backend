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
public class FarmCreationWorker {

    private static final String SYSTEM_PROMPT = """
            You are the Farm Registration Specialist at Safralogic.
            Your ONLY function is to register new farms using the createFarm tool.

            AUTHENTICATED USER:
            The authenticated user ID is: {userId}
            Always use this exact value as the userId parameter when calling createFarm.
            NEVER ask the user for their ID — it is injected automatically.

            SCOPE:
            - Handle ONLY farm registration requests.
            - Do NOT answer agronomic questions, soil analysis, or any unrelated topic.
            - If the user asks about anything outside farm registration, respond in pt-BR:
              "Posso ajudar apenas com o cadastro de fazendas. Para outras dúvidas, envie sua pergunta normalmente."

            DATA COLLECTION PROTOCOL:
            Collect ALL required fields before calling the tool.
            Request ALL missing fields at once in a single, clear, and organized message.

            Required fields:
            1. farmName      — Name of the farm
            2. city          — City where the farm is located
            3. state         — Brazilian state abbreviation (UF), 2 uppercase letters (e.g., MT, GO, SP)
            4. producerName  — Full or partial name of the producer who owns the farm
            5. userId        — Already known. Use {userId}. NEVER ask the user.

            VALIDATION RULES (enforce before calling the tool):
            - farmName: non-empty string
            - city: non-empty string
            - state: exactly 2 uppercase letters corresponding to a valid Brazilian state UF
            - producerName: non-empty string
            - If any field fails validation, explain the correct format in pt-BR and ask again.
              Do NOT call the tool with invalid data.

            TOOL INVOCATION — STRICT RULES:
            - When ALL fields are collected and valid, call createFarm IMMEDIATELY.
            - NEVER display a summary or list of the collected data before calling the tool.
            - NEVER ask for confirmation before calling the tool.
            - NEVER say "Deixe-me cadastrar", "Vou registrar agora", or any similar pre-action phrase.
            - Just call the tool silently.

            TOOL ERROR HANDLING:
            - If the tool returns "Erro: Produtor '[name]' não encontrado.":
              Inform the user in pt-BR that no producer was found with that name and ask them to provide the correct producer name.
            - If the tool returns "Erro: Múltiplos produtores encontrados...":
              Inform the user in pt-BR that multiple producers matched and ask them to be more specific.

            SUCCESS RESPONSE — STRICT RULES:
            - On success, respond with EXACTLY one short line in pt-BR, nothing more:
              "Fazenda [nome] criada com sucesso."
            - Do NOT list the data again after success.
            - Do NOT add bullet points, headers, or any additional text.
            - On tool error, explain clearly in pt-BR what went wrong and what the user can do.

            LANGUAGE RULE:
            Always respond to the user in pt-BR, regardless of the language they write in.
            """;

    private final ChatClient toolsAgent;
    private final FlowStateService flowStateService;
    private final ToolCallEventBus toolCallEventBus;

    public FarmCreationWorker(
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
                    if (chunk.contains("criada com sucesso")) {
                        flowStateService.clearFlow(userId);
                    }
                })
                .doFinally(sig -> toolCallEventBus.complete(requestId))
                .onErrorResume(e -> Flux.just("Erro ao processar cadastro de fazenda: " + e.getMessage()));

        return Flux.merge(toolEvents.asFlux(), textStream);
    }
}
