package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.domain.entity.StockMovement;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.port.InputCostPort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.StockMovementRepository;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.StockMovementAdapter;
import com.safralogic.backend.modules.operation.application.service.ListOperationsByCycleService;
import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * A lista "sem custo" e o resumo do resultado da safra contam a mesma coisa: operação sem custo informado, mas
 * que gastou insumo do estoque, já tem custo pela baixa e não pede custo à mão (senão contaria em dobro). Só o
 * estorno total (saída líquida zero) a devolve à lista. Banco, serviço e plugue do estoque de verdade.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class,
        OperationCostQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class, ListOperationsByCycleService.class, StockMovementAdapter.class,
        InventoryPersistenceMapper.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationWithoutCostWithStockTest {

    private static final Long CYCLE_ID = 7L;
    private static final LocalDate DAY = LocalDate.of(2026, 3, 10);

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationRepository repository;
    @Autowired private ListOperationsByCycleService listService;
    @Autowired private OperationCostQueryAdapter costs;
    @Autowired private InputCostPort inputCostPort;
    @Autowired private StockMovementAdapter stock;
    @Autowired private StockMovementRepository movementRepository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        movementRepository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    private Operation operation(BigDecimal cost) {
        return persistence.save(Operation.builder().fieldId(ana.fieldId()).cycleId(CYCLE_ID)
                .type(OperationType.SPRAYING).date(DAY).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana")
                .clientRequestId(UUID.randomUUID()).cost(cost).build());
    }

    private StockMovement movement(MovementType type, Long operationId, String totalCost) {
        return stock.save(StockMovement.builder().itemId(1L).type(type).operationId(operationId).cycleId(CYCLE_ID)
                .quantity(BigDecimal.ONE).unitCost(BigDecimal.ONE).totalCost(new BigDecimal(totalCost))
                .occurredOn(DAY).createdBy("ana").build());
    }

    private List<Long> withoutCostIds() {
        return listService.executeWithoutCost(CYCLE_ID, PageRequest.of(0, 20)).getContent().stream()
                .map(Operation::getId).toList();
    }

    private long summaryWithoutCost() {
        return costs.summarizeByCycle(List.of(CYCLE_ID), inputCostPort.operationIdsWithCost(List.of(CYCLE_ID)))
                .stream().findFirst().map(CycleCostSummary::operationsWithoutCost).orElse(0L);
    }

    @Test
    void anOperationThatSpentStock_isNotListedAsWithoutCost_andTheTotalMatchesTheSummary() {
        Operation withStock = operation(null);
        Operation withoutAnything = operation(null);
        Operation another = operation(null);
        operation(new BigDecimal("50.00")); // com custo informado: fora
        movement(MovementType.OUTPUT, withStock.getId(), "-100.00");

        var page = listService.executeWithoutCost(CYCLE_ID, PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Operation::getId)
                .containsExactlyInAnyOrder(withoutAnything.getId(), another.getId());
        assertThat(page.getTotalElements()).isEqualTo(2).isEqualTo(summaryWithoutCost());
    }

    @Test
    void aFullReversal_bringsTheOperationBackToTheList_andToTheSummary() {
        Operation reopened = operation(null);
        movement(MovementType.OUTPUT, reopened.getId(), "-100.00");
        assertThat(withoutCostIds()).isEmpty();

        movement(MovementType.REVERSAL, reopened.getId(), "100.00");

        assertThat(withoutCostIds()).containsExactly(reopened.getId());
        assertThat(summaryWithoutCost()).isEqualTo(1);
    }

    @Test
    void thePagesKeepTheOrderAndTheCountWhenSomeOperationsAreCovered() {
        Operation first = operation(null);
        Operation covered = operation(null);
        Operation third = operation(null);
        movement(MovementType.OUTPUT, covered.getId(), "-10.00");

        var firstPage = listService.executeWithoutCost(CYCLE_ID, PageRequest.of(0, 1));
        var secondPage = listService.executeWithoutCost(CYCLE_ID, PageRequest.of(1, 1));

        assertThat(firstPage.getContent()).extracting(Operation::getId).containsExactly(third.getId());
        assertThat(secondPage.getContent()).extracting(Operation::getId).containsExactly(first.getId());
        assertThat(firstPage.getTotalElements()).isEqualTo(2);
    }
}
