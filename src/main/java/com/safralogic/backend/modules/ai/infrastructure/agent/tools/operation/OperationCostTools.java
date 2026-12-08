package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationLabels.operationsLink;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationCostToolRequest;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationCostEditor;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Lançar o custo de uma operação pelo chat. Só PROPÕE; grava no Confirmar, com o dono do contexto, e o Desfazer
 * devolve o custo anterior (inclusive "sem custo") só se ninguém o mudou desde então.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationCostTools {

    private final ToolCallEventBus toolCallEventBus;
    private final OperationCostEditor operations;
    private final OwnedFieldFinder fieldFinder;
    private final ActionProposer pendingActionService;

    @Tool(description = """
            Proposes setting the total cost (custo, in reais) of an operation, pending or already done. Nothing is saved:
            the user must click Confirmar on the card shown in the chat (and can undo afterwards).
            Use when the user gives a cost: "a pulverização custou 1.500 reais", "lance R$ 800 de custo no plantio do Talhão Norte".
            The cost comes from the user exactly as said: never estimate or compute it. Get the operation ID with
            searchPendingOperationsByField (pending ones) or listOperationsWithoutCost (any status, no cost yet).
            A closed season no longer accepts cost changes. Never show the ID to the user.
            """)
    public String registerOperationCost(OperationCostToolRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.REGISTER_OPERATION_COST, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                BigDecimal cost = request.cost();
                if (!Operation.isValidCost(cost)) {
                    return call.fail("Informe o custo em reais, de 0 para cima, com até 10 dígitos inteiros e 2 casas decimais.");
                }
                Operation current = operations.findOperationById(request.operationId(), userId);
                List<Edits.Field<Operation>> fields = List.of(Edits.number("cost", "Custo (R$)", Operation::getCost, cost));
                if (Edits.changed(current, fields).isEmpty()) {
                    return call.fail("Nada para alterar: a operação já está com esse custo.");
                }
                Field field = fieldFinder.findFieldById(current.getFieldId(), userId);

                Long operationId = current.getId();
                String link = operationsLink(field.getId());
                String what = current.getType().getDescription() + " " + NameRefs.named("no talhão", field.getIdentification());
                List<String> summary = new ArrayList<>();
                summary.add("Operação: " + what);
                summary.addAll(Edits.lines(current, fields));

                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link,
                                ReversibleEdit.<Operation>of(
                                        () -> operations.findOperationById(operationId, userId), current, fields,
                                        (base, values) -> operations.updateCost(operationId, values.of("cost", base.getCost()), userId),
                                        "Custo da operação registrado: R$ " + Edits.decimal(cost) + ".",
                                        "Voltar o custo para " + moneyOrNone(current.getCost()),
                                        "O custo da operação voltou para " + moneyOrNone(current.getCost()) + ".",
                                        link)));
                if (refused != null) {
                    return refused;
                }
                return ToolReplies.awaitingConfirmation("custo de " + what);
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao lançar o custo", e);
        }
    }

    private static String moneyOrNone(BigDecimal cost) {
        return cost == null ? "sem custo" : "R$ " + Edits.decimal(cost);
    }

}
