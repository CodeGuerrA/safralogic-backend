package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Resumo das operações pelos ids, para o extrato do estoque: uma consulta para o lote, só do dono (a operação de
 * outro usuário não aparece, mesmo com o id certo) e sem a operação excluída.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationSummaryListTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;
    private Hierarchy bruno;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
    }

    private Long save(Hierarchy owner, String userId, OperationType type, LocalDate date, OperationStatus status) {
        return persistence.save(Operation.builder().fieldId(owner.fieldId()).type(type).date(date)
                .time(LocalTime.NOON).area(BigDecimal.ONE).status(status).createdBy(userId).build()).getId();
    }

    @Test
    void summaries_comeWithTypeDateAndTheFieldName_ofAnyStatus() {
        Long fertilizing = save(ana, "ana", OperationType.FERTILIZING, LocalDate.of(2026, 11, 16), OperationStatus.COMPLETED);
        Long planting = save(ana, "ana", OperationType.PLANTING, LocalDate.of(2026, 11, 1), OperationStatus.PENDING);

        List<OperationSummary> found = query.listSummariesByIdsAndUserId(List.of(fertilizing, planting), "ana");

        assertThat(found).extracting(OperationSummary::id, OperationSummary::type, OperationSummary::date)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(fertilizing, OperationType.FERTILIZING, LocalDate.of(2026, 11, 16)),
                        org.assertj.core.groups.Tuple.tuple(planting, OperationType.PLANTING, LocalDate.of(2026, 11, 1)));
        assertThat(found).allSatisfy(summary -> {
            assertThat(summary.fieldId()).isEqualTo(ana.fieldId());
            assertThat(summary.fieldName()).isNotBlank();
        });
    }

    @Test
    void anotherUsersOperation_isNotReturned_evenWithTheRightId() {
        Long mine = save(ana, "ana", OperationType.FERTILIZING, LocalDate.of(2026, 11, 16), OperationStatus.COMPLETED);
        Long theirs = save(bruno, "bruno", OperationType.SPRAYING, LocalDate.of(2026, 11, 16), OperationStatus.COMPLETED);

        List<OperationSummary> found = query.listSummariesByIdsAndUserId(List.of(mine, theirs), "ana");

        assertThat(found).extracting(OperationSummary::id).containsExactly(mine);
    }

    @Test
    void aDeletedOperation_isLeftOut_andNoIdsMeansNoQuery() {
        Long id = save(ana, "ana", OperationType.FERTILIZING, LocalDate.of(2026, 11, 16), OperationStatus.COMPLETED);
        new org.springframework.transaction.support.TransactionTemplate(tm).executeWithoutResult(status ->
                em.getEntityManager().createNativeQuery("UPDATE operations SET active = false WHERE id = :id")
                        .setParameter("id", id).executeUpdate());

        assertThat(query.listSummariesByIdsAndUserId(List.of(id), "ana")).isEmpty();
        assertThat(query.listSummariesByIdsAndUserId(List.of(), "ana")).isEmpty();
    }

    @Test
    void moreIdsThanOneBatch_isSplit_andStillFindsTheRealOne() {
        Long real = save(ana, "ana", OperationType.FERTILIZING, LocalDate.of(2026, 11, 16), OperationStatus.COMPLETED);
        List<Long> ids = new java.util.ArrayList<>(java.util.stream.LongStream.rangeClosed(100_000L, 101_500L).boxed().toList());
        ids.add(real);

        assertThat(query.listSummariesByIdsAndUserId(ids, "ana")).extracting(OperationSummary::id).containsExactly(real);
    }
}
