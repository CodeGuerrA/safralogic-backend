package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.application.service.RestoreOperationService;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** Restaurar operação excluída: a posse (dono do talhão) vai na consulta; talhão excluído bloqueia. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationRestoreTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private FieldRepository fieldRepository;
    @Autowired private FarmRepository farmRepository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    private Operation excludedOperation() {
        Operation saved = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());
        saved.deactivate(LocalDateTime.now());
        persistence.save(saved);
        assertThat(query.findByIdAndUserId(saved.getId(), "ana")).isEmpty();
        return saved;
    }

    @Test
    void theOwnerRestoresAnExcludedOperation() {
        Operation excluded = excludedOperation();

        Operation restored = persistence.restore(excluded.getId(), "ana").orElseThrow();

        assertThat(restored.isActive()).isTrue();
        assertThat(restored.getDeactivatedAt()).isNull();
        assertThat(restored.getUpdatedAt()).isNotNull(); // entra no feed de mudanças
        assertThat(query.findByIdAndUserId(excluded.getId(), "ana")).isPresent();
    }

    @Test
    void anotherUserCannotRestoreItNorLearnItExists() {
        Operation excluded = excludedOperation();

        assertThat(persistence.restore(excluded.getId(), "bruno")).isEmpty();
        assertThat(query.findByIdAndUserId(excluded.getId(), "ana")).isEmpty(); // continua excluída
        assertThatThrownBy(() -> new RestoreOperationService(query, persistence, org.mockito.Mockito.mock(
                com.safralogic.backend.modules.operation.application.service.OperationAccessGuard.class)).execute(excluded.getId(), "bruno"))
                .isInstanceOf(OperationNotFoundException.class);
    }

    @Test
    void anOperationOfAnExcludedFieldDoesNotComeBack() {
        Operation excluded = excludedOperation();
        new TransactionTemplate(tm).executeWithoutResult(s -> {
            var field = fieldRepository.findById(ana.fieldId()).orElseThrow();
            field.setActive(false);
            fieldRepository.saveAndFlush(field);
        });

        assertThat(persistence.restore(excluded.getId(), "ana")).isEmpty();
    }

    @Test
    void restoringAnActiveOperationIsIdempotentForItsOwnerOnly() {
        Operation active = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());
        RestoreOperationService service = new RestoreOperationService(query, persistence, org.mockito.Mockito.mock(
                com.safralogic.backend.modules.operation.application.service.OperationAccessGuard.class));

        assertThat(service.execute(active.getId(), "ana").getId()).isEqualTo(active.getId());
        assertThatThrownBy(() -> service.execute(active.getId(), "bruno"))
                .isInstanceOf(OperationNotFoundException.class);
    }

    @Test
    void anOperationOfAnExcludedFarmDoesNotComeBack() {
        Operation excluded = excludedOperation();
        new TransactionTemplate(tm).executeWithoutResult(s -> {
            var farm = farmRepository.findById(ana.farmId()).orElseThrow();
            farm.setActive(false);
            farmRepository.saveAndFlush(farm);
        });

        assertThat(persistence.restore(excluded.getId(), "ana")).isEmpty();
    }
}
