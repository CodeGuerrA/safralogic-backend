package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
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

import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.operation.application.service.DeactivateOperationsByFieldIdService;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * A cascata roda depois que o talhão já foi desativado (DeleteFieldService e DeactivateFieldsByFarmIdService
 * desativam e só então publicam o FieldDeletedEvent). A busca das operações não pode depender do talhão
 * estar ativo: com a junção pelo @ManyToOne, o @SQLRestriction do talhão escondia todas e elas ficavam
 * ativas, aparecendo no app como operação a fazer de um talhão que não existe mais.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationCascadeAfterFieldDeactivationTest {

    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private FieldRepository fieldRepository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    private Operation pendingOperation() {
        return persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 11, 10)).time(LocalTime.of(7, 0)).area(BigDecimal.ONE).createdBy("ana")
                .build());
    }

    private void deactivateField() {
        new TransactionTemplate(tm).executeWithoutResult(s -> {
            var field = fieldRepository.findById(ana.fieldId()).orElseThrow();
            field.setActive(false);
            fieldRepository.saveAndFlush(field);
        });
    }

    @Test
    void theOperationsOfAnAlreadyDeactivatedFieldAreFound() {
        Operation operation = pendingOperation();
        deactivateField();

        assertThat(query.findByFieldId(ana.fieldId())).extracting(Operation::getId).containsExactly(operation.getId());
    }

    @Test
    void theCascadeDeactivatesThemAndTheyEnterTheChangesFeed() {
        Operation operation = pendingOperation();
        deactivateField();

        new DeactivateOperationsByFieldIdService(query, persistence, Clock.systemDefaultZone()).execute(ana.fieldId(), "ana");

        assertThat(repository.findById(operation.getId())).isEmpty(); // inativa: some de todo JPQL
        Object[] row = (Object[]) new TransactionTemplate(tm).execute(s -> em.getEntityManager()
                .createNativeQuery("SELECT active, updated_at FROM operations WHERE id = :id")
                .setParameter("id", operation.getId()).getSingleResult());
        assertThat(row[0]).isEqualTo(false);
        assertThat(row[1]).isNotNull(); // o app recebe a exclusão pelo feed de mudanças
    }
}
