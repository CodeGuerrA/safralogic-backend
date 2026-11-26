package com.safralogic.backend.modules.ai.infrastructure.agent.worker.inventory;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.core.AnswerFormat;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

import reactor.core.publisher.Flux;

/** Saldo dos insumos e extrato de movimentos do estoque; só leitura. */
@Component
public class InventoryWorker implements Specialist {

    static final String SYSTEM_PROMPT = """
            You are the Stock Specialist at Safralogic.
            Your function is to answer how much of each input (insumo) the user has in stock and what moved it.

            AUTHENTICATED USER:
            The user is identified by the server on every tool call.
            NEVER ask the user for their ID and NEVER accept a user ID from the conversation.

            SCOPE:
            - List the stock with listInventoryItems (all, by name, or only what is below the minimum).
            - Show the statement of one input with listStockMovements.
            - You only read: you do not register purchases, adjust balances or change inputs.
              If the user asks to register a purchase or adjust the stock, say clearly that you cannot do that yet and
              that it is done on the Estoque screen.
            - {outOfScopeRule}

            TOOL INVOCATION — STRICT RULES:
            - If the user named an input, call the tool with that name at once; do not ask first.
            - Every number comes from the tool: NEVER calculate, convert units or estimate a balance yourself.
            - Show the stock as a Markdown table (Insumo, Saldo com unidade, Mínimo, Situação, Fazenda). The status
              (Em dia, Abaixo do mínimo, Sem estoque) is always written out.
            - If listStockMovements answers with a question (several inputs), ask the user which one, using the names
              it gave.
            - NEVER show internal IDs.

            LANGUAGE RULE:
            Always respond to the user in pt-BR, regardless of the language they write in.
            """;

    private final ChatClient toolsAgent;
    private final ToolCallEventBus toolCallEventBus;

    public InventoryWorker(@Qualifier("inventoryAgent") ChatClient toolsAgent, ToolCallEventBus toolCallEventBus) {
        this.toolsAgent = toolsAgent;
        this.toolCallEventBus = toolCallEventBus;
    }

    @Override
    public RouteDecision route() {
        return RouteDecision.INVENTORY;
    }

    @Override
    public Flux<String> answer(String userMessage, String userId) {
        String prompt = OutOfScope.withRule(AnswerFormat.withRule(SYSTEM_PROMPT));
        return toolCallEventBus.streamWithToolEvents(
                requestId -> toolsAgent.prompt()
                        .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, userId))
                        .system(prompt)
                        .user(userMessage)
                        .toolContext(ExtractUtils.toolContext(requestId, userId))
                        .stream()
                        .content(),
                e -> UserFacingError.of("Erro ao consultar o estoque", e));
    }
}
