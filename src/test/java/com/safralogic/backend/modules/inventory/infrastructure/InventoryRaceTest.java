package com.safralogic.backend.modules.inventory.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.service.ConsumeOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.InventoryAccessGuard;
import com.safralogic.backend.modules.inventory.application.service.ListStockMovementsService;
import com.safralogic.backend.modules.inventory.application.service.RegisterStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.UpdateInventoryItemService;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.InventoryItemAdapter;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.OperationInputAdapter;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.StockMovementAdapter;
import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.shared.testsupport.RaceSupport;
import com.safralogic.backend.shared.testsupport.RaceSupport.Outcome;

/**
 * Duas gravações no mesmo insumo ao mesmo tempo, largadas por uma barreira (molde do
 * {@code OperationReadModifyWriteConcurrencyTest}). Sem o lock da linha, as duas leriam o saldo antigo e a
 * segunda baixa sobrescreveria a primeira: o saldo passaria a valer mais do que o extrato soma.
 */
@DataJpaTest
@Import({ CreateInventoryItemService.class, FindInventoryItemService.class, RegisterStockEntryService.class,
        UpdateInventoryItemService.class, ListStockMovementsService.class, ConsumeOperationInputsService.class,
        InventoryItemAdapter.class, StockMovementAdapter.class, OperationInputAdapter.class,
        InventoryPersistenceMapper.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class InventoryRaceTest {

    private static final String ANA = "ana";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    @Autowired private CreateInventoryItemService createService;
    @Autowired private FindInventoryItemService findService;
    @Autowired private RegisterStockEntryService entryService;
    @Autowired private UpdateInventoryItemService updateService;
    @Autowired private ConsumeOperationInputsService consumeService;
    @Autowired private ListStockMovementsService movementsService;
    @Autowired private OperationInputPort inputPort;
    @Autowired private javax.sql.DataSource dataSource;
    @MockitoBean private InventoryAccessGuard accessGuard;

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @BeforeEach
    void clean() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM operation_inputs");
        jdbc.update("DELETE FROM stock_movements");
        jdbc.update("DELETE FROM inventory_items");
    }

    private InventoryItem item(String quantity, String unitCost) {
        return createService.execute(new CreateInventoryItemService.Request(2L, "Ureia 45%",
                InputCategory.FERTILIZER, InventoryUnit.KG, null, bd(quantity), bd(unitCost), ANA));
    }

    private BigDecimal ledgerSum(Long itemId) {
        return movementsService.execute(itemId, ANA, PageRequest.of(0, 500)).getContent().stream()
                .map(StockMovement::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void twoFinalizationsCompetingForTheLastBalance_oneWins_theOtherIsRefused() throws Exception {
        InventoryItem item = item("10", "2");
        inputPort.save(OperationInput.builder().operationId(1L).itemId(item.getId()).quantity(bd("6")).build());
        inputPort.save(OperationInput.builder().operationId(2L).itemId(item.getId()).quantity(bd("6")).build());

        List<Outcome<Boolean>> outcomes = RaceSupport.runConcurrently(List.of(
                finalizing(1L), finalizing(2L)));

        assertThat(outcomes).filteredOn(Outcome::succeeded).hasSize(1);
        assertThat(outcomes).filteredOn(outcome -> !outcome.succeeded()).singleElement()
                .satisfies(refused -> assertThat(refused.failure()).isInstanceOfSatisfying(
                        InventoryBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)));
        BigDecimal balance = findService.execute(item.getId(), ANA).getBalance();
        assertThat(balance).isEqualByComparingTo("4");
        assertThat(balance).isEqualByComparingTo(ledgerSum(item.getId()));
    }

    @Test
    void manyFinalizationsTakingTheSameItem_neverLoseAnOutput() throws Exception {
        InventoryItem item = item("100", "2");
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (long operationId = 1; operationId <= 8; operationId++) {
            inputPort.save(OperationInput.builder().operationId(operationId).itemId(item.getId())
                    .quantity(bd("5")).build());
            attempts.add(finalizing(operationId));
        }

        List<Outcome<Boolean>> outcomes = RaceSupport.runConcurrently(attempts);

        assertThat(outcomes).allMatch(Outcome::succeeded);
        BigDecimal balance = findService.execute(item.getId(), ANA).getBalance();
        assertThat(balance).isEqualByComparingTo("60");
        assertThat(balance).isEqualByComparingTo(ledgerSum(item.getId()));
    }

    @Test
    void concurrentEntries_keepTheBalanceEqualToTheStatement_andTheAverageCostWeighted() throws Exception {
        InventoryItem item = item("100", "3");
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String price = i % 2 == 0 ? "2" : "4";
            attempts.add(() -> {
                entryService.execute(new RegisterStockEntryService.Request(item.getId(), bd("10"), bd(price), DAY,
                        null, ANA));
                return true;
            });
        }

        List<Outcome<Boolean>> outcomes = RaceSupport.runConcurrently(attempts);

        assertThat(outcomes).allMatch(Outcome::succeeded);
        InventoryItem result = findService.execute(item.getId(), ANA);
        assertThat(result.getBalance()).isEqualByComparingTo("180");
        assertThat(result.getBalance()).isEqualByComparingTo(ledgerSum(item.getId()));
        // 100 a 3,00 + 40 a 2,00 + 40 a 4,00 = 540 / 180 = 3,00 (a ordem muda o arredondamento por passo, não o valor)
        assertThat(result.getAverageCost()).isCloseTo(bd("3.0000"), within(bd("0.0005")));
    }

    @Test
    void renamingWhileAnEntryLands_doesNotEraseTheEntry() throws Exception {
        InventoryItem item = item("100", "3");

        List<Outcome<Boolean>> outcomes = RaceSupport.runConcurrently(List.of(
                () -> {
                    entryService.execute(new RegisterStockEntryService.Request(item.getId(), bd("50"), bd("3"), DAY,
                            null, ANA));
                    return true;
                },
                () -> {
                    updateService.execute(new UpdateInventoryItemService.Request(item.getId(), "Ureia",
                            InputCategory.FERTILIZER, null, ANA));
                    return true;
                }));

        assertThat(outcomes).allMatch(Outcome::succeeded);
        InventoryItem result = findService.execute(item.getId(), ANA);
        assertThat(result.getName()).isEqualTo("Ureia");
        assertThat(result.getBalance()).isEqualByComparingTo("150");
    }

    private Callable<Boolean> finalizing(Long operationId) {
        return () -> {
            consumeService.execute(new OperationCompletedEvent(operationId, 7L, 5L, DAY, ANA));
            return true;
        };
    }
}
