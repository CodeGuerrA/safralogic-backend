package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.StaleProposalException;
import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.UndoPlan;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.facade.StockWriter;
import com.safralogic.backend.modules.inventory.domain.dto.StockChange;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * Compra e ajuste de estoque pelo chat. Só PROPÕE; grava no Confirmar, com o dono do contexto do servidor. O
 * Desfazer só vale se o saldo do insumo continua o que a ação deixou: senão alguém lançou outra coisa no meio e
 * voltar o saldo apagaria o lançamento dela.
 */
@Component
@RequiredArgsConstructor
public class InventoryWriteTools {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String LINK = "/estoque";
    private static final int MAX_TEXT_LENGTH = 255;

    private final ToolCallEventBus toolCallEventBus;
    private final StockItemNameResolver itemResolver;
    private final StockWriter writer;
    private final ActionProposer pendingActionService;

    @Tool(description = """
            Proposes registering a PURCHASE (entrada, compra) of an input (insumo) in the user's stock: adds the
            quantity to the balance and recalculates the average cost. Nothing is saved: the user must click
            Confirmar on the card shown in the chat (and can undo afterwards while the balance is unchanged).
            Use when the user says: "comprei 200 litros de glifosato a R$ 38,50 o litro", "dê entrada em 50 sacos de adubo".
            The quantity and the unit price come from the user exactly as said: never estimate or compute them. If the
            price per unit was not said, ASK for it before calling. Pass the input name (part of it is enough).
            purchaseDate (yyyy-MM-dd) only when the user gave the day; omit it for today.
            """)
    public String registerStockEntry(
            @ToolParam(description = "The name of the input (insumo), e.g. 'Glifosato'.") String itemName,
            @ToolParam(description = "Quantity bought, in the input's own unit, greater than zero, up to 3 decimal places.") BigDecimal quantity,
            @ToolParam(description = "Price of ONE unit in reais, 0 or more, up to 4 decimal places, exactly as the user said.") BigDecimal unitCost,
            @ToolParam(required = false, description = "The day of the purchase, format yyyy-MM-dd, not in the future. Omit for today.") String purchaseDate,
            @ToolParam(required = false, description = "Optional note, up to 255 characters (e.g. the supplier).") String note,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.REGISTER_STOCK_ENTRY, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                if (!InventoryItem.isValidEntry(quantity, unitCost)) {
                    return call.fail("Informe a quantidade (maior que zero) e o preço de cada unidade (0 ou mais).");
                }
                if (tooLong(note)) {
                    return call.fail("A observação aceita até " + MAX_TEXT_LENGTH + " caracteres.");
                }
                LocalDate day = nowDate();
                if (!NameRefs.isMissing(purchaseDate)) {
                    try {
                        day = LocalDate.parse(purchaseDate.strip());
                    } catch (DateTimeParseException e) {
                        return call.fail("Não entendi a data da compra. Diga o dia, o mês e o ano, por exemplo 20/11/2026.");
                    }
                    if (!InventoryItem.isValidEntryDate(day, nowDate())) {
                        return call.fail("A data da compra não pode ser futura.");
                    }
                }
                StockItemNameResolver.Resolution resolution = itemResolver.resolve(userId, itemName);
                if (!resolution.found()) {
                    return call.fail(resolution.message());
                }
                StockItemView item = resolution.item();
                String unit = InventoryLabels.unit(item.unit());
                BigDecimal expectedAfter = item.balance().add(quantity);

                Long itemId = item.itemId();
                LocalDate purchaseDay = day;
                String noteText = NameRefs.isMissing(note) ? null : note.strip();
                List<String> summary = new ArrayList<>();
                summary.add("Insumo: " + label(userId, item));
                summary.add("Quantidade comprada: +" + Edits.decimal(quantity) + " " + unit);
                summary.add("Preço por " + unit + ": R$ " + Edits.decimal(unitCost));
                summary.add("Data da compra: " + day.format(DATE));
                summary.add("Saldo: " + Edits.decimal(item.balance()) + " " + unit + " → " + Edits.decimal(expectedAfter)
                        + " " + unit);
                if (noteText != null) {
                    summary.add("Observação: " + noteText);
                }

                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.CREATE, summary, LINK,
                                () -> enterNow(userId, itemId, item.name(), unit, quantity, unitCost, purchaseDay,
                                        noteText)));
                if (refused != null) {
                    return refused;
                }
                return ToolReplies.awaitingConfirmation("compra de " + item.name());
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao registrar a compra", e);
        }
    }

    @Tool(description = """
            Proposes an INVENTORY ADJUSTMENT (ajuste, contagem) of an input: takes the stock balance to the quantity the
            user counted, and the difference becomes a statement entry with the reason. Nothing is saved: the user must
            click Confirmar on the card, which shows the balance before and after, and can undo afterwards while the
            balance is unchanged.
            Use when the user says: "contei 120 litros de glifosato", "ajuste o saldo do adubo para 80 sacos, caiu na chuva".
            countedBalance is what the user counted (the new balance, not the difference). The reason is MANDATORY and
            comes from the user: ASK for it before calling; never invent it. Pass the input name (part of it is enough).
            """)
    public String adjustStock(
            @ToolParam(description = "The name of the input (insumo), e.g. 'Glifosato'.") String itemName,
            @ToolParam(description = "The counted balance, in the input's own unit, 0 or more, up to 3 decimal places.") BigDecimal countedBalance,
            @ToolParam(description = "Why the balance is being adjusted, in the user's words, up to 255 characters. Mandatory.") String reason,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.ADJUST_STOCK, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                if (!InventoryItem.isValidCount(countedBalance)) {
                    return call.fail("Informe o saldo contado (0 ou mais).");
                }
                String why = NameRefs.isMissing(reason) ? "" : reason.strip();
                if (why.isEmpty()) {
                    return call.fail("Pergunte à pessoa o motivo do ajuste: ele é obrigatório para ajustar o estoque.");
                }
                if (tooLong(why)) {
                    return call.fail("O motivo aceita até " + MAX_TEXT_LENGTH + " caracteres: peça um texto mais curto.");
                }
                StockItemNameResolver.Resolution resolution = itemResolver.resolve(userId, itemName);
                if (!resolution.found()) {
                    return call.fail(resolution.message());
                }
                StockItemView item = resolution.item();
                if (Edits.same(item.balance(), countedBalance.setScale(3, RoundingMode.HALF_EVEN))) {
                    return call.fail("Nada para ajustar: o saldo de " + item.name() + " já é "
                            + Edits.decimal(item.balance()) + " " + InventoryLabels.unit(item.unit()) + ".");
                }
                String unit = InventoryLabels.unit(item.unit());
                BigDecimal difference = countedBalance.subtract(item.balance());

                Long itemId = item.itemId();
                BigDecimal shownBalance = item.balance();
                List<String> summary = List.of("Insumo: " + label(userId, item),
                        "Saldo no sistema: " + Edits.decimal(item.balance()) + " " + unit + " → "
                                + Edits.decimal(countedBalance) + " " + unit,
                        "Diferença: " + (difference.signum() > 0 ? "+" : "") + Edits.decimal(difference) + " " + unit,
                        "Motivo: " + why);

                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, LINK,
                                () -> adjustNow(userId, itemId, item.name(), unit, shownBalance, countedBalance, why)));
                if (refused != null) {
                    return refused;
                }
                return ToolReplies.awaitingConfirmation("ajuste do estoque de " + item.name());
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao ajustar o estoque", e);
        }
    }

    /** O Confirmar da compra: grava e entrega o Desfazer, que cancela a compra se o saldo é o que ela deixou. */
    private ActionResult enterNow(String userId, Long itemId, String name, String unit, BigDecimal quantity,
            BigDecimal unitCost, LocalDate day, String note) {
        StockChange change = writer.registerStockEntry(itemId, quantity, unitCost, day, note, userId);
        UndoPlan undo = new UndoPlan(
                List.of("Cancelar a compra: o saldo volta a " + Edits.decimal(change.balanceBefore()) + " " + unit + "."),
                () -> {
                    undoOnlyWhileBalanceIsUnchanged(() -> writer.cancelStockEntry(itemId, change.movementId(),
                            change.balanceAfter(), userId));
                    return ActionResult.saved("Compra cancelada: o saldo de " + name + " voltou a "
                            + Edits.decimal(change.balanceBefore()) + " " + unit + ".", LINK);
                });
        return ActionResult.savedWithUndo("Compra registrada: +" + Edits.decimal(quantity) + " " + unit + " de " + name
                + ". Saldo: " + Edits.decimal(change.balanceAfter()) + " " + unit + ".", LINK, undo);
    }

    /** O Confirmar do ajuste: recusa se o saldo mudou desde o cartão, e entrega o Desfazer. */
    private ActionResult adjustNow(String userId, Long itemId, String name, String unit, BigDecimal shownBalance,
            BigDecimal counted, String reason) {
        // A conferência do saldo do cartão roda dentro do caso de uso, com o insumo travado.
        StockChange change = refuseWhenBalanceChanged(
                () -> writer.adjustStockBalance(itemId, counted, shownBalance, reason, userId),
                StaleProposalException::new);
        UndoPlan undo = new UndoPlan(
                List.of("Voltar o saldo para " + Edits.decimal(change.balanceBefore()) + " " + unit + "."), () -> {
                    undoOnlyWhileBalanceIsUnchanged(() -> writer.adjustStockBalance(itemId, change.balanceBefore(),
                            change.balanceAfter(), "Desfeito pelo assistente: ajuste de inventário", userId));
                    return ActionResult.saved("O saldo de " + name + " voltou a " + Edits.decimal(change.balanceBefore())
                            + " " + unit + ".", LINK);
                });
        return ActionResult.savedWithUndo("Estoque ajustado: " + name + " agora tem " + Edits.decimal(change.balanceAfter())
                + " " + unit + ".", LINK, undo);
    }

    /** Só desfaz sobre o saldo que a ação deixou: outro lançamento no meio faria a volta apagá-lo. */
    private static void undoOnlyWhileBalanceIsUnchanged(Supplier<StockChange> undo) {
        refuseWhenBalanceChanged(undo, UndoConflictException::new);
    }

    /** A recusa de saldo mudado vem do caso de uso, que confere com o insumo travado; aqui vira a recusa do assistente. */
    private static StockChange refuseWhenBalanceChanged(Supplier<StockChange> write,
            Supplier<RuntimeException> refusal) {
        try {
            return write.get();
        } catch (InventoryBusinessException e) {
            if (e.getInventoryErrorCode() == InventoryErrorCode.INVENTORY_BALANCE_CHANGED) {
                throw refusal.get();
            }
            throw e;
        }
    }

    private String label(String userId, StockItemView item) {
        String farm = itemResolver.farmNameOf(userId, item);
        return farm.isBlank() ? item.name() : item.name() + " (" + NameRefs.named("fazenda", farm) + ")";
    }

    private static boolean tooLong(String text) {
        return text != null && text.strip().length() > MAX_TEXT_LENGTH;
    }
}
