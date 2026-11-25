package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.application.service.FinalizeOperationService;
import com.safralogic.backend.modules.operation.application.service.FindOperationService;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Posse da trava: a leitura travada só devolve a operação ao dono (autorização por objeto, 404 para o de outro
 * usuário), e a finalização do outro não grava nada.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FinalizeOperationService.class, FindOperationService.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OperationLockOwnershipTest {

    /** A safra é de outro módulo: aqui a trava de safra encerrada não é o assunto (ver OperationAccessGuardTest). */
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.safralogic.backend.modules.operation.application.service.OperationAccessGuard cycleGuard;


    @Autowired private FinalizeOperationService finalizeService;
    @Autowired private FindOperationService findService;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @MockitoBean private FieldFindPort fieldFindPort;
    // O retrato do ZARC não é o assunto destes testes de bloqueio: o recorder é simulado.
    @MockitoBean private PlantingProofRecorder proofRecorder;

    private Long anasOperation;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        SyncTestSupport.persistHierarchy(em, tm, "bruno");
        anasOperation = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build())
                .getId();
    }

    @Test
    void lockByIdAndUserId_returnsTheOperationToTheOwnerOnly() {
        TransactionTemplate tx = new TransactionTemplate(tm);

        java.util.Optional<?> owner = tx.execute(s -> query.findByIdAndUserIdForUpdate(anasOperation, "ana").map(e -> e.getId()));
        java.util.Optional<?> stranger = tx.execute(s -> query.findByIdAndUserIdForUpdate(anasOperation, "bruno").map(e -> e.getId()));
        assertThat(owner).isPresent();
        assertThat(stranger).isEmpty();
    }

    @Test
    void finalizeByAnotherUser_isNotFoundAndWritesNothing() {
        assertThatThrownBy(() -> finalizeService.execute(anasOperation, "bruno", "Relato do Bruno"))
                .isInstanceOf(OperationNotFoundException.class);

        Operation stored = query.findById(anasOperation).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(stored.getCompletionNotes()).isNull();
    }

    @Test
    void lockedReadForUpdateByAnotherUser_isNotFound() {
        TransactionTemplate tx = new TransactionTemplate(tm);

        assertThatThrownBy(() -> tx.execute(s -> findService.executeForUpdate(anasOperation, "bruno")))
                .isInstanceOf(OperationNotFoundException.class);
        Operation own = tx.execute(s -> findService.executeForUpdate(anasOperation, "ana"));
        assertThat(own).isNotNull();
    }
}
