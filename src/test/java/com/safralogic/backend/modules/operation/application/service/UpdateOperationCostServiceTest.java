package com.safralogic.backend.modules.operation.application.service;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationCostQueryAdapter;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationPersistenceAdapter;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationQueryAdapter;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Corrigir o custo sem reabrir, com banco de verdade: a operação finalizada recebe o custo e nada mais muda, a safra
 * encerrada recusa sem gravar e a operação de outro dono responde como inexistente, sem sequer olhar a safra.
 * Fonte: security-fundamentals.md (autorização por objeto: o dono entra na consulta, antes de carregar).
 */
@DataJpaTest
@RecordApplicationEvents
@Import({ CrossModulePortsTestConfig.class, UpdateOperationCostService.class, FindOperationService.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationCostQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class UpdateOperationCostServiceTest {

    private static final long CYCLE_ID = 7L;

    @Autowired private UpdateOperationCostService service;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationCostQueryAdapter costs;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private ApplicationEvents events;
    @MockitoBean private CycleFindPort cycleFindPort;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        theCycleIs(CycleStatus.ACTIVE);
    }

    private void theCycleIs(CycleStatus status) {
        when(cycleFindPort.findById(CYCLE_ID))
                .thenReturn(Optional.of(Cycle.builder().id(CYCLE_ID).fieldId(ana.fieldId()).status(status).build()));
    }

    private Operation completedWithoutCost() {
        return persistence.save(Operation.builder().fieldId(ana.fieldId()).cycleId(CYCLE_ID)
                .type(OperationType.SPRAYING).status(OperationStatus.COMPLETED).completionNotes("Aplicado 2 L/ha")
                .productDescription("Fungicida").dosage("2 L/ha").equipment("Uniport").operator("João")
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());
    }

    private Operation stored(Long id) {
        return query.findById(id).orElseThrow();
    }

    @Test
    void aCompletedOperationReceivesTheCost_andNothingElseChanges() {
        Operation before = completedWithoutCost();

        Operation returned = service.execute(before.getId(), new BigDecimal("1533.95"), "ana");

        Operation after = stored(before.getId());
        assertThat(returned.getCost()).isEqualByComparingTo("1533.95");
        assertThat(after.getCost()).isEqualByComparingTo("1533.95");
        // Status, relato, produto e demais dados ficam iguais: reabrir é o que mexeria no estoque do insumo.
        assertThat(after.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(after).usingRecursiveComparison().ignoringFields("cost", "updatedAt")
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class).isEqualTo(before);
    }

    @Test
    void theCorrectionPublishesNoDomainEvent_soNoListenerRunsOnTheCompletedOperation() {
        Operation before = completedWithoutCost();

        service.execute(before.getId(), new BigDecimal("80.00"), "ana");

        List<String> domainEvents = events.stream()
                .map(event -> event instanceof PayloadApplicationEvent<?> payload ? payload.getPayload() : event)
                .map(payload -> payload.getClass().getName())
                .filter(name -> name.startsWith("com.safralogic"))
                .toList();
        assertThat(domainEvents).isEmpty();
    }

    @Test
    void aPendingOperationAlsoReceivesTheCost_andNullClearsIt() {
        Operation pending = persistence.save(Operation.builder().fieldId(ana.fieldId()).cycleId(CYCLE_ID)
                .type(OperationType.PLANTING).date(LocalDate.of(2026, 3, 22)).time(LocalTime.NOON)
                .area(BigDecimal.ONE).createdBy("ana").build());

        service.execute(pending.getId(), new BigDecimal("10.50"), "ana");
        assertThat(stored(pending.getId()).getCost()).isEqualByComparingTo("10.50");
        assertThat(stored(pending.getId()).getStatus()).isEqualTo(OperationStatus.PENDING);

        service.execute(pending.getId(), null, "ana");
        assertThat(stored(pending.getId()).getCost()).isNull();
    }

    @Test
    void aCompletedCycleRefusesWith422_andDoesNotWrite() {
        Operation before = completedWithoutCost();
        theCycleIs(CycleStatus.COMPLETED);

        assertThatThrownBy(() -> service.execute(before.getId(), new BigDecimal("100.00"), "ana"))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_COST_CYCLE_COMPLETED);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(e.getMessage()).doesNotContain(String.valueOf(CYCLE_ID));
                });

        Operation after = stored(before.getId());
        assertThat(after.getCost()).isNull();
        assertThat(after.getUpdatedAt()).isEqualTo(before.getUpdatedAt());
    }

    @Test
    void anotherOwnersOperation_is404LikeAMissingOne_withoutLookingAtTheCycleNorWriting() {
        Operation anas = completedWithoutCost();

        assertThatThrownBy(() -> service.execute(anas.getId(), new BigDecimal("1.00"), "bob"))
                .isInstanceOf(OperationNotFoundException.class);
        assertThatThrownBy(() -> service.execute(anas.getId() + 999, new BigDecimal("1.00"), "ana"))
                .isInstanceOf(OperationNotFoundException.class);

        assertThat(stored(anas.getId()).getCost()).isNull();
        verify(cycleFindPort, never()).findById(anyLong());
    }

    @Test
    void anInvalidValueIsRefusedByTheEntity_andDoesNotWrite() {
        Operation before = completedWithoutCost();

        assertThatThrownBy(() -> service.execute(before.getId(), new BigDecimal("-5"), "ana"))
                .hasMessageContaining("Custo inválido");

        assertThat(stored(before.getId()).getCost()).isNull();
    }

    @Test
    void afterTheCorrection_theCycleResultCountsOneOperationLessWithoutCost() {
        Operation withoutCost = completedWithoutCost();
        persistence.save(Operation.builder().fieldId(ana.fieldId()).cycleId(CYCLE_ID).type(OperationType.SPRAYING)
                .date(LocalDate.of(2026, 3, 23)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana")
                .cost(new BigDecimal("200.00")).build());
        assertThat(costs.summarizeByCycle(List.of(CYCLE_ID), List.of()).get(0).operationsWithoutCost()).isEqualTo(1);

        service.execute(withoutCost.getId(), new BigDecimal("300.00"), "ana");

        var summary = costs.summarizeByCycle(List.of(CYCLE_ID), List.of()).get(0);
        assertThat(summary.operationsWithoutCost()).isZero();
        assertThat(summary.totalCost()).isEqualByComparingTo("500.00");
    }
}
