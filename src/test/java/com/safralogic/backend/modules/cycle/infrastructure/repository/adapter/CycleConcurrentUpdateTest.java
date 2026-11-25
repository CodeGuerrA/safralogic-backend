package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.service.CompleteCycleService;
import com.safralogic.backend.modules.cycle.application.service.CycleSeasonService;
import com.safralogic.backend.modules.cycle.application.service.OwnedCycle;
import com.safralogic.backend.modules.cycle.domain.dto.CompleteCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.dto.RecordHarvestDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.port.OperationCostPort;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Lançar a colheita e concluir a safra ao mesmo tempo: cada um lia a safra, mudava o próprio pedaço e
 * gravava a safra inteira por cima, então o segundo apagava o que o primeiro tinha gravado (a safra
 * concluída voltava a ativa, ou a colheita sumia). Com @Version, quem chega depois recebe o conflito (409)
 * em vez de sobrescrever em silêncio. Regra: principios/concurrency-and-consistency.md, itens 3, 7 e 8.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, CyclePersistenceAdapter.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class,
        CycleSeasonService.class, CompleteCycleService.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class CycleConcurrentUpdateTest {

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private CycleQueryAdapter query;
    @Autowired private CycleSeasonService seasonService;
    @Autowired private CompleteCycleService completeService;
    @Autowired private CycleRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @MockitoBean private VisitFindPort visitFindPort;
    @MockitoBean private OperationFindPort operationFindPort;
    @MockitoBean private OperationCostPort costPort;
    @MockitoBean private com.safralogic.backend.modules.inventory.domain.port.InputCostPort inputCostPort;

    private Hierarchy ana;
    private Cycle cycle;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        Mockito.reset(visitFindPort, operationFindPort);
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        cycle = persistence.save(Cycle.builder().fieldId(ana.fieldId()).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2025, 10, 1)).status(CycleStatus.ACTIVE).createdBy("ana").build());
    }

    @Test
    void harvestAndCompleteAtTheSameTime_oneWinsAndTheOtherGetsAConflict() throws Exception {
        // Barreira: as duas já leram a safra ativa e nenhuma gravou ainda, que é a janela da corrida.
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        Mockito.when(visitFindPort.existsOpenByCycleId(cycle.getId())).thenAnswer(inv -> {
            bothHaveRead.await(10, TimeUnit.SECONDS);
            return false;
        });

        Callable<Void> complete = () -> {
            completeService.execute(new CompleteCycleDomainRequest(cycle.getId()));
            return null;
        };
        Callable<Void> harvest = () -> {
            OwnedCycle owned = new OwnedCycle(query.findById(cycle.getId()).orElseThrow(),
                    Field.builder().id(ana.fieldId()).area(BigDecimal.TEN).build());
            bothHaveRead.await(10, TimeUnit.SECONDS);
            seasonService.recordHarvest(owned, new RecordHarvestDomainRequest(cycle.getId(),
                    new BigDecimal("500"), null, null));
            return null;
        };

        List<Throwable> failures = runTogether(complete, harvest);

        assertThat(failures).hasSize(1);
        assertThat(failures.get(0)).isInstanceOfSatisfying(CycleBusinessException.class, conflict -> {
            assertThat(conflict.getErrorCode()).isEqualTo(CycleErrorCode.CYCLE_CONCURRENT_MODIFICATION.getMessageKey());
            assertThat(conflict.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
        });

        // Nenhuma gravação foi perdida: o estado final é o do vencedor, inteiro.
        Cycle stored = query.findById(cycle.getId()).orElseThrow();
        boolean completeWon = stored.getStatus() == CycleStatus.COMPLETED;
        if (completeWon) {
            assertThat(stored.getEndDate()).isNotNull();
            assertThat(stored.getHarvestedBags()).isNull();
        } else {
            assertThat(stored.getStatus()).isEqualTo(CycleStatus.ACTIVE);
            assertThat(stored.getEndDate()).isNull();
            assertThat(stored.getHarvestedBags()).isEqualByComparingTo("500");
        }
    }

    @Test
    void aStaleCycleIsRefusedEvenWithoutAnyRaceInFlight() {
        Cycle first = query.findById(cycle.getId()).orElseThrow();
        Cycle second = query.findById(cycle.getId()).orElseThrow();

        first.complete(LocalDate.of(2026, 3, 1));
        persistence.save(first);

        second.recordHarvest(new BigDecimal("10"), null, null, BigDecimal.TEN);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> persistence.save(second))
                .isInstanceOf(CycleBusinessException.class)
                .extracting(e -> ((CycleBusinessException) e).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void aRowCreatedBeforeTheVersionColumnExistedStartsAtZeroAndCanBeSaved() {
        // Linha antiga: o INSERT não menciona a versão, quem preenche é o DEFAULT 0 da coluna.
        new org.springframework.transaction.support.TransactionTemplate(tm).executeWithoutResult(status ->
                em.getEntityManager().createNativeQuery("""
                        insert into cycles (field_id, name, culture, start_date, status, created_at)
                        values (:field, 'Antiga', 'Milho', '2025-01-01', 'ACTIVE', current_timestamp)""")
                        .setParameter("field", ana.fieldId()).executeUpdate());
        repository.deleteById(cycle.getId());

        Cycle legacy = query.findAllByFieldId(ana.fieldId()).get(0);

        assertThat(legacy.getVersion()).isZero();
        legacy.complete(LocalDate.of(2026, 3, 1));
        assertThat(persistence.save(legacy).getVersion()).isEqualTo(1L);
    }

    private static List<Throwable> runTogether(Callable<Void> first, Callable<Void> second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Void>> futures = pool.invokeAll(List.of(first, second), 30, TimeUnit.SECONDS);
            List<Throwable> failures = new ArrayList<>();
            for (Future<Void> future : futures) {
                try {
                    future.get();
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
            return failures;
        } finally {
            pool.shutdownNow();
        }
    }
}
