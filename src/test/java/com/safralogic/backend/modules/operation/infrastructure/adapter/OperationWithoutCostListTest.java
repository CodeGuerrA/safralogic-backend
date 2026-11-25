package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SortOrder;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * A lista "sem custo" da safra: só as ativas do ciclo sem custo, da mais recente à mais antiga (data, hora e id
 * decrescentes), em páginas que não pulam nem repetem operação, e o {@code sort} do pedido não muda a ordem.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class,
        OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class, OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationWithoutCostListTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    private Operation save(long cycleId, LocalDate date, LocalTime time, BigDecimal cost) {
        return persistence.save(Operation.builder().fieldId(ana.fieldId()).cycleId(cycleId)
                .type(OperationType.SPRAYING).date(date).time(time).area(BigDecimal.ONE).createdBy("ana")
                .clientRequestId(UUID.randomUUID()).cost(cost).build());
    }

    private List<Long> ids(PageResult<Operation> page) {
        return page.content().stream().map(Operation::getId).toList();
    }

    @Test
    void returnsOnlyTheActiveOperationsOfTheCycleWithoutCost_mostRecentFirst() {
        LocalDate day = LocalDate.of(2026, 3, 10);
        Operation oldest = save(7L, day, LocalTime.of(8, 0), null);
        Operation sameDayLater = save(7L, day, LocalTime.of(15, 0), null);
        Operation sameMomentFirst = save(7L, day.plusDays(1), LocalTime.of(9, 0), null);
        Operation sameMomentSecond = save(7L, day.plusDays(1), LocalTime.of(9, 0), null); // desempate pelo id
        save(7L, day.plusDays(5), LocalTime.NOON, new BigDecimal("10.00")); // com custo: fora
        save(8L, day.plusDays(6), LocalTime.NOON, null); // outra safra: fora
        Operation deleted = save(7L, day.plusDays(7), LocalTime.NOON, null);
        Operation loaded = query.findById(deleted.getId()).orElseThrow();
        loaded.deactivate(LocalDateTime.now());
        persistence.save(loaded); // excluída: fora

        PageResult<Operation> page = query.listWithoutCostByCycleId(7L, List.of(), new PageQuery(0, 20, List.of()));

        assertThat(ids(page)).containsExactly(sameMomentSecond.getId(), sameMomentFirst.getId(),
                sameDayLater.getId(), oldest.getId());
        assertThat(page.totalElements()).isEqualTo(4);
    }

    @Test
    void pagesDoNotSkipNorRepeat_andTheRequestSortDoesNotChangeTheOrder() {
        LocalDate day = LocalDate.of(2026, 3, 10);
        List<Long> newestFirst = List.of(
                save(7L, day.plusDays(4), LocalTime.NOON, null).getId(),
                save(7L, day.plusDays(3), LocalTime.NOON, null).getId(),
                save(7L, day.plusDays(2), LocalTime.NOON, null).getId(),
                save(7L, day.plusDays(1), LocalTime.NOON, null).getId(),
                save(7L, day, LocalTime.NOON, null).getId());
        List<SortOrder> ascendingByDate = List.of(new SortOrder("date", true, false));

        PageResult<Operation> first = query.listWithoutCostByCycleId(7L, List.of(), new PageQuery(0, 2, ascendingByDate));
        PageResult<Operation> second = query.listWithoutCostByCycleId(7L, List.of(), new PageQuery(1, 2, ascendingByDate));
        PageResult<Operation> third = query.listWithoutCostByCycleId(7L, List.of(), new PageQuery(2, 2, ascendingByDate));

        assertThat(ids(first)).containsExactly(newestFirst.get(0), newestFirst.get(1));
        assertThat(ids(second)).containsExactly(newestFirst.get(2), newestFirst.get(3));
        assertThat(ids(third)).containsExactly(newestFirst.get(4));
        assertThat(first.totalElements()).isEqualTo(5);
    }

    @Test
    void aCycleWithEveryCostFilledGivesAnEmptyPage() {
        save(7L, LocalDate.of(2026, 3, 10), LocalTime.NOON, new BigDecimal("1.00"));

        PageResult<Operation> page = query.listWithoutCostByCycleId(7L, List.of(), new PageQuery(0, 20, List.of()));

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
    }
}
