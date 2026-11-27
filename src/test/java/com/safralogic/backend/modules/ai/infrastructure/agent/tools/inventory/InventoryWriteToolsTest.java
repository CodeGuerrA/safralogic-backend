package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.facade.StockWriter;
import com.safralogic.backend.modules.inventory.domain.dto.StockChange;
import com.safralogic.backend.modules.inventory.domain.dto.StockItemView;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

/** Compra e ajuste de estoque pelo chat: só propõem; o Desfazer só vale se o saldo é o que a ação deixou. */
class InventoryWriteToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final StockItemNameResolver resolver = mock(StockItemNameResolver.class);
    private final StockWriter writer = mock(StockWriter.class);
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    private final InventoryWriteTools tools = new InventoryWriteTools(bus, resolver, writer, actions.service);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final AtomicReference<BigDecimal> balance = new AtomicReference<>(new BigDecimal("100.000"));

    private StockItemView view() {
        return new StockItemView(7L, 2L, "Glifosato", InputCategory.PESTICIDE, InventoryUnit.L, balance.get(),
                new BigDecimal("30.0000"));
    }

    @BeforeEach
    void setUp() {
        lenient().when(resolver.resolve(USER, "Glifosato"))
                .thenAnswer(call -> new StockItemNameResolver.Resolution(view(), null));
        lenient().when(resolver.farmNameOf(eq(USER), any())).thenReturn("Boa Vista");
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static InventoryBusinessException balanceChanged() {
        return new InventoryBusinessException(InventoryErrorCode.INVENTORY_BALANCE_CHANGED, "O saldo mudou");
    }

    // ---------- compra ----------

    @Test
    void entry_onlyProposes_andTheConfirmWritesWithTheUserFromTheContext() {
        when(writer.registerStockEntry(eq(7L), eq(bd("50")), eq(bd("38.5")), any(), any(), eq(USER)))
                .thenReturn(new StockChange(11L, bd("50"), bd("38.5"), bd("100"), bd("150")));

        String reply = tools.registerStockEntry("Glifosato", bd("50"), bd("38.5"), null, null, context);

        verify(writer, never()).registerStockEntry(any(), any(), any(), any(), any(), any());
        assertThat(reply).contains("NADA foi gravado");
        assertThat(actions.store.last().type()).isEqualTo(ActionType.CREATE);
        assertThat(actions.store.last().summaryLines()).anyMatch(line -> line.startsWith("Insumo: Glifosato"));

        var saved = actions.service.confirm(actions.store.last().id(), USER);

        verify(writer).registerStockEntry(eq(7L), eq(bd("50")), eq(bd("38.5")), any(), any(), eq(USER));
        assertThat(saved.undoActionId()).isNotNull();
    }

    @Test
    void entry_invalidQuantityOrPrice_proposesNothing() {
        assertThat(tools.registerStockEntry("Glifosato", bd("0"), bd("38.5"), null, null, context)).contains("quantidade");
        assertThat(tools.registerStockEntry("Glifosato", bd("5"), bd("-1"), null, null, context)).contains("preço");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void entry_futureOrBadDate_proposesNothing() {
        assertThat(tools.registerStockEntry("Glifosato", bd("5"), bd("1"), "2999-01-01", null, context))
                .contains("futura");
        assertThat(tools.registerStockEntry("Glifosato", bd("5"), bd("1"), "ontem", null, context)).contains("data");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void entry_itemNotFound_proposesNothing() {
        when(resolver.resolve(USER, "Nada")).thenReturn(new StockItemNameResolver.Resolution(null, "Não encontrei"));

        assertThat(tools.registerStockEntry("Nada", bd("5"), bd("1"), null, null, context)).contains("Não encontrei");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void entry_undoCancelsThePurchase_whenTheBalanceIsWhatItLeft() {
        when(writer.registerStockEntry(eq(7L), any(), any(), any(), any(), eq(USER)))
                .thenReturn(new StockChange(11L, bd("50"), bd("38.5"), bd("100"), bd("150")));
        tools.registerStockEntry("Glifosato", bd("50"), bd("38.5"), null, null, context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        var undone = actions.service.undo(saved.undoActionId(), USER);

        verify(writer).cancelStockEntry(7L, 11L, bd("150"), USER);
        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
    }

    @Test
    void entry_undoAfterTheBalanceChanged_failsAndWritesNothing() {
        when(writer.registerStockEntry(eq(7L), any(), any(), any(), any(), eq(USER)))
                .thenReturn(new StockChange(11L, bd("50"), bd("38.5"), bd("100"), bd("150")));
        when(writer.cancelStockEntry(any(), any(), any(), any())).thenThrow(balanceChanged());
        tools.registerStockEntry("Glifosato", bd("50"), bd("38.5"), null, null, context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        var undone = actions.service.undo(saved.undoActionId(), USER);

        // O saldo é conferido pelo caso de uso, com o insumo travado: o assistente só entrega o saldo esperado.
        verify(writer).cancelStockEntry(7L, 11L, bd("150"), USER);
        assertThat(undone.status()).isEqualTo(ActionStatus.FAILED);
    }

    // ---------- ajuste ----------

    @Test
    void adjust_requiresTheReason() {
        String reply = tools.adjustStock("Glifosato", bd("80"), "  ", context);

        assertThat(reply).contains("motivo");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void adjust_sameBalance_proposesNothing() {
        assertThat(tools.adjustStock("Glifosato", bd("100"), "contagem", context)).contains("Nada para ajustar");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void adjust_negativeCount_proposesNothing() {
        assertThat(tools.adjustStock("Glifosato", bd("-1"), "contagem", context)).contains("saldo");
        assertThat(actions.store.all()).isEmpty();
    }

    @Test
    void adjust_showsBeforeAndAfter_andTheConfirmWrites() {
        when(writer.adjustStockBalance(7L, bd("80"), bd("100.000"), "caiu na chuva", USER))
                .thenReturn(new StockChange(12L, bd("-20"), bd("30"), bd("100"), bd("80")));

        tools.adjustStock("Glifosato", bd("80"), "caiu na chuva", context);

        assertThat(actions.store.last().type()).isEqualTo(ActionType.UPDATE);
        assertThat(actions.store.last().summaryLines()).anyMatch(l -> l.contains("100") && l.contains("80"))
                .contains("Motivo: caiu na chuva");
        verify(writer, never()).adjustStockBalance(any(), any(), any(), any(), any());

        actions.service.confirm(actions.store.last().id(), USER);

        verify(writer).adjustStockBalance(7L, bd("80"), bd("100.000"), "caiu na chuva", USER);
    }

    @Test
    void adjust_confirmAfterTheBalanceMoved_isRefusedAndWritesNothing() {
        when(writer.adjustStockBalance(any(), any(), any(), any(), any())).thenThrow(balanceChanged());
        tools.adjustStock("Glifosato", bd("80"), "contagem", context);

        var result = actions.service.confirm(actions.store.last().id(), USER);

        // O saldo que o cartão mostrou segue para o caso de uso, que o confere com o insumo travado.
        verify(writer).adjustStockBalance(7L, bd("80"), bd("100.000"), "contagem", USER);
        assertThat(result.status()).isEqualTo(ActionStatus.FAILED);
    }

    @Test
    void adjust_undoPutsTheBalanceBack_onlyWhileItIsWhatTheAdjustmentLeft() {
        when(writer.adjustStockBalance(7L, bd("80"), bd("100.000"), "contagem", USER))
                .thenReturn(new StockChange(12L, bd("-20"), bd("30"), bd("100"), bd("80")));
        tools.adjustStock("Glifosato", bd("80"), "contagem", context);
        var saved = actions.service.confirm(actions.store.last().id(), USER);

        var undone = actions.service.undo(saved.undoActionId(), USER);

        verify(writer).adjustStockBalance(eq(7L), eq(bd("100")), eq(bd("80")), any(), eq(USER));
        assertThat(undone.status()).isEqualTo(ActionStatus.UNDONE);
    }

    // ---------- BOLA ----------

    @Test
    void anotherAccountsItem_isNeverFound_soNothingIsProposed() {
        when(resolver.resolve("outro", "Glifosato"))
                .thenReturn(new StockItemNameResolver.Resolution(null, "Não encontrei nenhum insumo"));
        ToolContext other = new ToolContext(ExtractUtils.toolContext("req-2", "outro"));

        assertThat(tools.registerStockEntry("Glifosato", bd("5"), bd("1"), null, null, other))
                .contains("Não encontrei");
        assertThat(actions.store.all()).isEmpty();
        verify(resolver).resolve("outro", "Glifosato");
        verify(resolver, never()).resolve(eq(USER), any());
    }
}
