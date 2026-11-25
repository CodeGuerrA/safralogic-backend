package com.safralogic.backend.modules.inventory.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.listener.OperationStatusEventListener;
import com.safralogic.backend.modules.inventory.application.service.AdjustStockService;
import com.safralogic.backend.modules.inventory.application.service.ConsumeOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.DeleteInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.InventoryAccessGuard;
import com.safralogic.backend.modules.inventory.application.service.ListInventoryItemsService;
import com.safralogic.backend.modules.inventory.application.service.ListOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.ListStockMovementsService;
import com.safralogic.backend.modules.inventory.application.service.RegisterStockEntryService;
import com.safralogic.backend.modules.inventory.application.service.ReplaceOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.ReverseOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.UpdateInventoryItemService;
import com.safralogic.backend.modules.inventory.domain.dto.CycleInputCost;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.dto.OperationInputLine;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.port.InputCostPort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.StockMovementRepository;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.InventoryItemAdapter;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.OperationInputAdapter;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.StockMovementAdapter;
import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.application.event.OperationReopenedEvent;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;

/**
 * O estoque inteiro contra o banco: cadastro, compra, planejamento na operação, baixa ao finalizar, estorno ao
 * reabrir e as leituras paginadas. A transação é a dos serviços, como em produção; as posses de fazenda e de
 * operação são do guarda, simulado aqui (a posse real tem os seus próprios testes nos módulos dela).
 */
@DataJpaTest
@Import({ CreateInventoryItemService.class, FindInventoryItemService.class, ListInventoryItemsService.class,
        UpdateInventoryItemService.class, DeleteInventoryItemService.class, RegisterStockEntryService.class,
        AdjustStockService.class, ListStockMovementsService.class, ReplaceOperationInputsService.class,
        ListOperationInputsService.class, ConsumeOperationInputsService.class, ReverseOperationInputsService.class,
        OperationStatusEventListener.class, InventoryItemAdapter.class, StockMovementAdapter.class,
        OperationInputAdapter.class, InventoryPersistenceMapper.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class InventoryStockFlowTest {

    private static final String ANA = "ana";
    private static final Long FARM = 2L;
    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    @Autowired private CreateInventoryItemService createService;
    @Autowired private FindInventoryItemService findService;
    @Autowired private ListInventoryItemsService listItemsService;
    @Autowired private UpdateInventoryItemService updateService;
    @Autowired private DeleteInventoryItemService deleteService;
    @Autowired private RegisterStockEntryService entryService;
    @Autowired private AdjustStockService adjustService;
    @Autowired private ListStockMovementsService movementsService;
    @Autowired private ReplaceOperationInputsService replaceService;
    @Autowired private ListOperationInputsService listInputsService;
    @Autowired private InputCostPort inputCostPort;
    @Autowired private StockMovementRepository movementRepository;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private javax.sql.DataSource dataSource;
    @MockitoBean private InventoryAccessGuard accessGuard;

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @BeforeEach
    void setup() {
        org.springframework.jdbc.core.JdbcTemplate cleaner = new org.springframework.jdbc.core.JdbcTemplate(dataSource);
        cleaner.update("DELETE FROM operation_inputs");
        cleaner.update("DELETE FROM stock_movements");
        cleaner.update("DELETE FROM inventory_items");
        when(accessGuard.activeFarmIds(anyString())).thenReturn(List.of(FARM));
        when(accessGuard.requireOwnedOperationForUpdate(anyLong(), anyString())).thenAnswer(inv -> ownedOperation(
                inv.getArgument(0), OperationStatus.PENDING));
        when(accessGuard.requireOwnedOperation(anyLong(), anyString())).thenAnswer(inv -> ownedOperation(
                inv.getArgument(0), OperationStatus.PENDING));
    }

    private static InventoryAccessGuard.OwnedOperation ownedOperation(Long id, OperationStatus status) {
        return new InventoryAccessGuard.OwnedOperation(
                Operation.builder().id(id).fieldId(7L).cycleId(5L).date(DAY).status(status).build(), FARM);
    }

    private InventoryItem newItem(String name, String quantity, String unitCost) {
        return createService.execute(new CreateInventoryItemService.Request(FARM, name, InputCategory.FERTILIZER,
                InventoryUnit.KG, null, quantity == null ? null : bd(quantity), unitCost == null ? null : bd(unitCost),
                ANA));
    }

    private void finalizeOperation(Long operationId) {
        new TransactionTemplate(tm).executeWithoutResult(status -> events
                .publishEvent(new OperationCompletedEvent(operationId, 7L, 5L, DAY, ANA)));
    }

    private void reopenOperation(Long operationId) {
        new TransactionTemplate(tm)
                .executeWithoutResult(status -> events.publishEvent(new OperationReopenedEvent(operationId, ANA)));
    }

    private List<StockMovement> ledger(Long itemId) {
        return movementsService.execute(itemId, ANA, PageRequest.of(0, 100)).getContent();
    }

    @Test
    void anItemWithAnInitialBalance_startsWithAnEntryInTheStatement() {
        InventoryItem item = newItem("Ureia 45%", "100", "2.50");

        assertThat(item.getBalance()).isEqualByComparingTo("100");
        assertThat(item.getAverageCost()).isEqualByComparingTo("2.50");
        assertThat(ledger(item.getId())).singleElement().satisfies(entry -> {
            assertThat(entry.getType()).isEqualTo(MovementType.ENTRY);
            assertThat(entry.getNote()).isEqualTo("Saldo inicial");
        });
    }

    @Test
    void anItemWithoutAnInitialBalance_startsEmpty_andRefusesHalfOfIt() {
        assertThat(newItem("Glifosato", null, null).getBalance()).isEqualByComparingTo("0");

        assertThatThrownBy(() -> newItem("Soja semente", "10", null)).isInstanceOfSatisfying(
                InventoryBusinessException.class, e -> assertThat(e.getInventoryErrorCode())
                        .isEqualTo(InventoryErrorCode.INVENTORY_INITIAL_STOCK_INCOMPLETE));
    }

    @Test
    void theSameNameInTheSameFarm_isRefusedIgnoringCase() {
        newItem("Ureia 45%", null, null);

        assertThatThrownBy(() -> newItem("ureia 45%", null, null)).isInstanceOfSatisfying(
                InventoryBusinessException.class, e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void anItemOfAnotherUser_isNotFound() {
        InventoryItem item = newItem("Ureia 45%", "10", "2");

        assertThatThrownBy(() -> findService.execute(item.getId(), "bia")).isInstanceOfSatisfying(
                InventoryBusinessException.class, e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> entryService.execute(new RegisterStockEntryService.Request(item.getId(), bd("1"),
                bd("1"), DAY, null, "bia"))).isInstanceOf(InventoryBusinessException.class);
        assertThatThrownBy(() -> movementsService.execute(item.getId(), "bia", PageRequest.of(0, 20)))
                .isInstanceOf(InventoryBusinessException.class);
        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo("10");
    }

    @Test
    void finalizingAnOperation_takesTheStockDown_atTheAverageCost() {
        InventoryItem item = newItem("Ureia 45%", "100", "2.50");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(item.getId(), bd("40"))), ANA);

        // planejar não baixa
        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo("100");

        finalizeOperation(9L);

        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo("60");
        List<StockMovement> ledger = ledger(item.getId());
        assertThat(ledger).extracting(StockMovement::getType).containsExactlyInAnyOrder(MovementType.ENTRY,
                MovementType.OUTPUT);
        StockMovement output = ledger.stream().filter(m -> m.getType() == MovementType.OUTPUT).findFirst().orElseThrow();
        assertThat(output.getTotalCost()).isEqualByComparingTo("-100.00");
        assertThat(output.getOperationId()).isEqualTo(9L);
        assertThat(inputCostPort.summarizeByCycle(List.of(5L))).containsExactly(new CycleInputCost(5L, bd("100.00")));
        OperationInputLine line = listInputsService.execute(9L, ANA).get(0);
        assertThat(line.consumed()).isTrue();
        assertThat(line.cost()).isEqualByComparingTo("100.00");
    }

    @Test
    void finalizingTwice_doesNotTakeTheStockDownTwice() {
        InventoryItem item = newItem("Ureia 45%", "100", "2.50");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(item.getId(), bd("40"))), ANA);

        finalizeOperation(9L);
        finalizeOperation(9L);

        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo("60");
    }

    @Test
    void reopeningTheOperation_reversesTheOutput_andKeepsTheOriginal() {
        InventoryItem item = newItem("Ureia 45%", "100", "2.50");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(item.getId(), bd("40"))), ANA);
        finalizeOperation(9L);

        reopenOperation(9L);
        reopenOperation(9L); // aviso repetido não estorna de novo

        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo("100");
        List<StockMovement> ledger = ledger(item.getId());
        assertThat(ledger).extracting(StockMovement::getType).containsExactlyInAnyOrder(MovementType.ENTRY,
                MovementType.OUTPUT, MovementType.REVERSAL);
        StockMovement output = ledger.stream().filter(m -> m.getType() == MovementType.OUTPUT).findFirst().orElseThrow();
        StockMovement reversal = ledger.stream().filter(m -> m.getType() == MovementType.REVERSAL).findFirst()
                .orElseThrow();
        assertThat(reversal.getReversesMovementId()).isEqualTo(output.getId());
        assertThat(inputCostPort.summarizeByCycle(List.of(5L))).singleElement()
                .satisfies(cost -> assertThat(cost.totalCost()).isEqualByComparingTo("0.00"));
        assertThat(listInputsService.execute(9L, ANA).get(0).consumed()).isFalse();
        // finalizar de novo baixa de novo, uma vez
        finalizeOperation(9L);
        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo("60");
    }

    @Test
    void finalizingWithoutEnoughBalance_isRefused_andNothingIsTakenDown() {
        InventoryItem enough = newItem("Ureia 45%", "100", "2.50");
        InventoryItem scarce = newItem("Glifosato", "5", "40");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(enough.getId(), bd("40")),
                new ReplaceOperationInputsService.Line(scarce.getId(), bd("6"))), ANA);

        assertThatThrownBy(() -> finalizeOperation(9L)).isInstanceOfSatisfying(InventoryBusinessException.class, e -> {
            assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
            assertThat(e.getPublicCode()).isEqualTo("INVENTORY_INSUFFICIENT_STOCK");
        });

        // nem o insumo que tinha saldo baixou: a baixa é tudo ou nada
        assertThat(findService.execute(enough.getId(), ANA).getBalance()).isEqualByComparingTo("100");
        assertThat(findService.execute(scarce.getId(), ANA).getBalance()).isEqualByComparingTo("5");
        assertThat(listInputsService.execute(9L, ANA)).allSatisfy(line -> assertThat(line.consumed()).isFalse());
        assertThat(listInputsService.execute(9L, ANA).get(1).shortage()).isEqualByComparingTo("1");
    }

    @Test
    void theOperationInputs_showTheBalanceTheShortageAndTheEstimatedCost() {
        InventoryItem item = newItem("Ureia 45%", "10", "3");

        List<OperationInputLine> lines = replaceService.execute(9L,
                List.of(new ReplaceOperationInputsService.Line(item.getId(), bd("12.5"))), ANA);

        assertThat(lines).singleElement().satisfies(line -> {
            assertThat(line.itemName()).isEqualTo("Ureia 45%");
            assertThat(line.balance()).isEqualByComparingTo("10");
            assertThat(line.shortage()).isEqualByComparingTo("2.5");
            assertThat(line.cost()).isEqualByComparingTo("37.50");
            assertThat(line.consumed()).isFalse();
        });
    }

    @Test
    void replacingTheInputs_replacesTheWholeList() {
        InventoryItem first = newItem("Ureia 45%", "10", "3");
        InventoryItem second = newItem("Glifosato", "10", "3");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(first.getId(), bd("1"))), ANA);

        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(first.getId(), bd("2")),
                new ReplaceOperationInputsService.Line(second.getId(), bd("3"))), ANA);

        assertThat(listInputsService.execute(9L, ANA)).extracting(OperationInputLine::quantity)
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(bd("2"), bd("3"));
        assertThat(replaceService.execute(9L, List.of(), ANA)).isEmpty();
    }

    @Test
    void anItemOfAnotherFarm_cannotBeUsedInTheOperation() {
        InventoryItem otherFarm = createService.execute(new CreateInventoryItemService.Request(99L, "Ureia",
                InputCategory.FERTILIZER, InventoryUnit.KG, null, null, null, ANA));

        assertThatThrownBy(() -> replaceService.execute(9L,
                List.of(new ReplaceOperationInputsService.Line(otherFarm.getId(), bd("1"))), ANA))
                .isInstanceOfSatisfying(InventoryBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void aFinalizedOperation_doesNotChangeItsInputs() {
        InventoryItem item = newItem("Ureia 45%", "10", "3");
        when(accessGuard.requireOwnedOperationForUpdate(anyLong(), anyString()))
                .thenAnswer(inv -> ownedOperation(inv.getArgument(0), OperationStatus.COMPLETED));

        assertThatThrownBy(() -> replaceService.execute(9L,
                List.of(new ReplaceOperationInputsService.Line(item.getId(), bd("1"))), ANA))
                .isInstanceOfSatisfying(InventoryBusinessException.class, e -> assertThat(e.getInventoryErrorCode())
                        .isEqualTo(InventoryErrorCode.INVENTORY_OPERATION_COMPLETED));
    }

    @Test
    void repeatedOrNonPositiveInputs_areRefused() {
        InventoryItem item = newItem("Ureia 45%", "10", "3");

        assertThatThrownBy(() -> replaceService.execute(9L, List.of(
                new ReplaceOperationInputsService.Line(item.getId(), bd("1")),
                new ReplaceOperationInputsService.Line(item.getId(), bd("2"))), ANA))
                .isInstanceOfSatisfying(InventoryBusinessException.class, e -> assertThat(e.getInventoryErrorCode())
                        .isEqualTo(InventoryErrorCode.INVENTORY_DUPLICATE_INPUT));
        assertThatThrownBy(() -> replaceService.execute(9L,
                List.of(new ReplaceOperationInputsService.Line(item.getId(), BigDecimal.ZERO)), ANA))
                .isInstanceOf(InventoryBusinessException.class);
    }

    @Test
    void anItemPlannedInAPendingOperation_cannotBeRemoved_butAFreeOneCan() {
        InventoryItem planned = newItem("Ureia 45%", "10", "3");
        InventoryItem free = newItem("Glifosato", "10", "3");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(planned.getId(), bd("1"))), ANA);

        assertThatThrownBy(() -> deleteService.execute(planned.getId(), ANA)).isInstanceOfSatisfying(
                InventoryBusinessException.class, e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        deleteService.execute(free.getId(), ANA);

        assertThatThrownBy(() -> findService.execute(free.getId(), ANA)).isInstanceOf(InventoryBusinessException.class);
    }

    @Test
    void renamingAnItem_keepsTheBalance() {
        InventoryItem item = newItem("Ureia 45%", "10", "3");

        InventoryItem renamed = updateService.execute(new UpdateInventoryItemService.Request(item.getId(), "Ureia",
                InputCategory.FERTILIZER, bd("20"), ANA));

        assertThat(renamed.getName()).isEqualTo("Ureia");
        assertThat(renamed.getBalance()).isEqualByComparingTo("10");
        assertThat(renamed.status().name()).isEqualTo("BELOW_MINIMUM");
    }

    @Test
    void theItemList_isPaginatedByName_withTheTotal_andFiltersLiterally() {
        for (int i = 1; i <= 25; i++) {
            newItem(String.format("Insumo %02d", i), null, null);
        }
        newItem("100% puro", null, null);
        PageRequest page = PageRequest.of(0, 20, Sort.by("name"));

        Page<InventoryItem> first = listItemsService.execute(ANA, new ItemSearch(null, null, false), page);
        Page<InventoryItem> second = listItemsService.execute(ANA, new ItemSearch(null, null, false),
                PageRequest.of(1, 20, Sort.by("name")));
        Page<InventoryItem> percent = listItemsService.execute(ANA, new ItemSearch(null, "100%", false), page);
        Page<InventoryItem> other = listItemsService.execute("bia", new ItemSearch(null, null, false), page);

        assertThat(first.getTotalElements()).isEqualTo(26);
        assertThat(first.getContent()).hasSize(20);
        assertThat(second.getContent()).hasSize(6);
        assertThat(percent.getContent()).extracting(InventoryItem::getName).containsExactly("100% puro");
        assertThat(other.getTotalElements()).isZero();
    }

    @Test
    void belowMinimumOnly_listsTheItemsUnderTheirMinimum() {
        InventoryItem low = newItem("Ureia 45%", "5", "3");
        updateService.execute(new UpdateInventoryItemService.Request(low.getId(), "Ureia 45%",
                InputCategory.FERTILIZER, bd("10"), ANA));
        InventoryItem fine = newItem("Glifosato", "50", "3");
        updateService.execute(new UpdateInventoryItemService.Request(fine.getId(), "Glifosato",
                InputCategory.PESTICIDE, bd("10"), ANA));
        newItem("Sem mínimo", "1", "3");

        Page<InventoryItem> result = listItemsService.execute(ANA, new ItemSearch(null, null, true),
                PageRequest.of(0, 20, Sort.by("name")));

        assertThat(result.getContent()).extracting(InventoryItem::getName).containsExactly("Ureia 45%");
    }

    @Test
    void theStatement_isPaginatedNewestFirst_andTheBalanceIsTheSumOfIt() {
        InventoryItem item = newItem("Ureia 45%", "100", "2");
        for (int i = 0; i < 24; i++) {
            entryService.execute(new RegisterStockEntryService.Request(item.getId(), bd("1"), bd("2"),
                    DAY.minusDays(i), null, ANA));
        }
        adjustService.execute(new AdjustStockService.Request(item.getId(), bd("110"), "Contagem", ANA));

        Page<StockMovement> first = movementsService.execute(item.getId(), ANA,
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "occurredOn", "id")));
        BigDecimal sum = movementRepository.findAll().stream()
                .filter(m -> m.getItemId().equals(item.getId()))
                .map(m -> m.getQuantity()).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(first.getTotalElements()).isEqualTo(26);
        assertThat(first.getContent()).hasSize(20);
        assertThat(first.getContent().get(0).getType()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(first.getContent()).isSortedAccordingTo(
                (a, b) -> b.getOccurredOn().compareTo(a.getOccurredOn()));
        assertThat(findService.execute(item.getId(), ANA).getBalance()).isEqualByComparingTo(sum).isEqualByComparingTo("110");
    }

    @Test
    void theDatabase_refusesANegativeBalance_evenIfTheCodeLetItThrough() {
        InventoryItem item = newItem("Ureia 45%", "1", "2");
        org.springframework.jdbc.core.JdbcTemplate jdbc = new org.springframework.jdbc.core.JdbcTemplate(dataSource);

        assertThatThrownBy(() -> jdbc.update("UPDATE inventory_items SET balance = -1 WHERE id = ?", item.getId()))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void anItemOfAnInactiveFarm_isNotListed() {
        newItem("Ureia", "10", "3");
        // a fazenda 2 deixou de ser ativa: o guarda só devolve as ativas
        when(accessGuard.activeFarmIds(ANA)).thenReturn(List.of(99L));

        Page<InventoryItem> page = listItemsService.execute(ANA, new ItemSearch(null, null, false),
                PageRequest.of(0, 20, Sort.by("name")));

        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    void anOperationThatSpentStock_isReportedAsHavingCost_untilItIsReopened() {
        InventoryItem urea = newItem("Ureia", "100", "2");
        replaceService.execute(9L, List.of(new ReplaceOperationInputsService.Line(urea.getId(), bd("30"))), ANA);

        finalizeOperation(9L);
        assertThat(inputCostPort.operationIdsWithCost(List.of(5L))).containsExactly(9L);

        reopenOperation(9L);
        assertThat(inputCostPort.operationIdsWithCost(List.of(5L))).isEmpty();
    }
}
