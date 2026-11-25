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

import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** Pendentes de todos os usuários numa janela de datas (alertas): só PENDING, só dentro da janela, com dono e nomes. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationPendingSummariesTest {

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

    private void save(LocalDate date, OperationStatus status) {
        save(ana, "ana", date, status);
    }

    private void save(Hierarchy owner, String userId, LocalDate date, OperationStatus status) {
        persistence.save(Operation.builder().fieldId(owner.fieldId()).type(OperationType.PLANTING).date(date)
                .time(LocalTime.NOON).area(BigDecimal.ONE).status(status).createdBy(userId).build());
    }

    @Test
    void pendingBetween_returnsOnlyPendingInsideTheWindow_withOwnerAndNames() {
        LocalDate today = LocalDate.now();
        save(today.minusDays(2), OperationStatus.PENDING);
        save(today.minusDays(40), OperationStatus.PENDING); // fora da janela
        save(today.plusDays(1), OperationStatus.COMPLETED);  // finalizada
        save(today.plusDays(3), OperationStatus.PENDING);

        List<PendingOperationSummary> found = query.listPendingSummariesBetween(today.minusDays(10), today.plusDays(7));

        assertThat(found).extracting(PendingOperationSummary::date).containsExactly(today.minusDays(2), today.plusDays(3));
        assertThat(found.get(0).userId()).isEqualTo("ana");
        assertThat(found.get(0).fieldId()).isEqualTo(ana.fieldId());
        assertThat(found.get(0).farmId()).isEqualTo(ana.farmId());
        assertThat(found.get(0).fieldName()).isNotBlank();
        assertThat(found.get(0).farmName()).isNotBlank();
    }

    @Test
    void pendingBetween_twoOwners_eachSummaryCarriesItsOwnOwner_andAnInactiveFieldIsLeftOut() {
        LocalDate today = LocalDate.now();
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
        Hierarchy carla = SyncTestSupport.persistHierarchy(em, tm, "carla");
        save(ana, "ana", today.minusDays(1), OperationStatus.PENDING);
        save(bruno, "bruno", today.minusDays(2), OperationStatus.PENDING);
        save(carla, "carla", today.minusDays(3), OperationStatus.PENDING);
        deactivateField(carla.fieldId()); // talhão excluído: a operação dele não gera alerta

        List<PendingOperationSummary> found = query.listPendingSummariesBetween(today.minusDays(10), today.plusDays(7));

        assertThat(found).extracting(PendingOperationSummary::userId, PendingOperationSummary::fieldId)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("ana", ana.fieldId()),
                        org.assertj.core.groups.Tuple.tuple("bruno", bruno.fieldId()));
    }

    @Test
    void pendingByIds_twoOwners_keepsEachOwner_andInactiveFieldIsLeftOut() {
        LocalDate today = LocalDate.now();
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
        Hierarchy carla = SyncTestSupport.persistHierarchy(em, tm, "carla");
        save(ana, "ana", today, OperationStatus.PENDING);
        save(bruno, "bruno", today, OperationStatus.PENDING);
        save(carla, "carla", today, OperationStatus.PENDING);
        deactivateField(carla.fieldId());
        List<Long> ids = repository.findAll().stream().map(o -> o.getId()).toList();

        assertThat(query.listPendingSummariesByIds(ids)).extracting(PendingOperationSummary::userId)
                .containsExactlyInAnyOrder("ana", "bruno");
    }

    @Test
    void pendingByIds_moreIdsThanOneBatch_isSplitAndStillFindsEverything() {
        LocalDate today = LocalDate.now();
        save(today, OperationStatus.PENDING);
        Long real = repository.findAll().get(0).getId();
        List<Long> ids = new java.util.ArrayList<>(java.util.stream.LongStream.rangeClosed(100_000L, 101_500L).boxed().toList());
        ids.add(real); // o id real fica no 2º lote

        assertThat(query.listPendingSummariesByIds(ids)).hasSize(1);
    }

    @Test
    void pendingBetweenForUser_returnsOnlyThatUsersPending_filteredInTheDatabase() {
        LocalDate today = LocalDate.now();
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
        save(ana, "ana", today.minusDays(2), OperationStatus.PENDING);
        save(ana, "ana", today.minusDays(3), OperationStatus.COMPLETED);
        save(ana, "ana", today.minusDays(40), OperationStatus.PENDING); // fora da janela
        save(bruno, "bruno", today.minusDays(2), OperationStatus.PENDING);

        List<PendingOperationSummary> found = query.listPendingSummariesBetween("ana", today.minusDays(10), today.minusDays(1));

        assertThat(found).extracting(PendingOperationSummary::userId, PendingOperationSummary::fieldId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("ana", ana.fieldId()));
        assertThat(query.listPendingSummariesBetween("carla", today.minusDays(10), today.minusDays(1))).isEmpty();
    }

    private void deactivateField(Long fieldId) {
        new org.springframework.transaction.support.TransactionTemplate(tm).executeWithoutResult(status ->
                em.getEntityManager().createNativeQuery("UPDATE fields SET active = false WHERE id = :id")
                        .setParameter("id", fieldId).executeUpdate());
    }

    @Test
    void pendingByIds_dropsFinalizedAndUnknownIds() {
        LocalDate today = LocalDate.now();
        save(today, OperationStatus.PENDING);
        save(today, OperationStatus.COMPLETED);
        List<Long> ids = repository.findAll().stream().map(o -> o.getId()).toList();

        List<PendingOperationSummary> found = query.listPendingSummariesByIds(java.util.stream.Stream.concat(ids.stream(), java.util.stream.Stream.of(99999L)).toList());

        assertThat(found).hasSize(1);
        assertThat(query.listPendingSummariesByIds(List.of())).isEmpty();
    }
}
