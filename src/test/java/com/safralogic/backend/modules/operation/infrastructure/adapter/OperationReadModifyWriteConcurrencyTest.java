package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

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

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.service.FinalizeOperationService;
import com.safralogic.backend.modules.operation.application.service.FindOperationService;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder;
import com.safralogic.backend.modules.operation.application.service.UpdateOperationService;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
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
 * Editar e finalizar a mesma operação ao mesmo tempo: o PUT lia a operação ainda pendente, a finalização
 * gravava COMPLETED e o PUT, que gravava a operação inteira a partir da leitura antiga, devolvia PENDING.
 * Com a leitura travada e a gravação na mesma transação, o PUT espera a finalização, relê COMPLETED e é
 * recusado pela regra da entidade.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FinalizeOperationService.class, UpdateOperationService.class, FindOperationService.class,
        OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class OperationReadModifyWriteConcurrencyTest {

    /** A safra é de outro módulo: aqui a trava de safra encerrada não é o assunto (ver OperationAccessGuardTest). */
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.safralogic.backend.modules.operation.application.service.OperationAccessGuard cycleGuard;


    @Autowired private FinalizeOperationService finalizeService;
    @Autowired private UpdateOperationService updateService;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @MockitoBean private FieldFindPort fieldFindPort;
    // O retrato do ZARC não é o assunto destes testes de bloqueio: o recorder é simulado.
    @MockitoBean private PlantingProofRecorder proofRecorder;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        // A busca do talhão fica entre a leitura da operação e a gravação: alarga a janela da corrida.
        doAnswer(inv -> {
            Thread.sleep(300);
            return Optional.of(Field.builder().id(ana.fieldId()).area(BigDecimal.TEN).identification("A1").build());
        }).when(fieldFindPort).findById(anyLong());
    }

    @Test
    void finalizeDuringAnEdit_isNotUndoneByTheEdit() throws Exception {
        Operation pending = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());

        CompletableFuture<Void> edit = CompletableFuture.runAsync(() -> {
            try {
                updateService.execute(new UpdateOperationDomainRequest(pending.getId(), ana.fieldId(), null,
                        OperationType.PLANTING, LocalDate.of(2026, 3, 22), LocalTime.NOON, BigDecimal.ONE,
                        null, null, null, null, null, null, null, null, "ana", null, false));
            } catch (RuntimeException refusedBecauseAlreadyCompleted) {
                // esperado quando a finalização chega primeiro: a regra da entidade recusa a edição
            }
        });
        Thread.sleep(100); // a edição já leu a operação e está na busca do talhão
        finalizeService.execute(pending.getId(), "ana", "Plantio concluído");
        edit.get();

        assertThat(query.findById(pending.getId()).orElseThrow().getStatus()).isEqualTo(OperationStatus.COMPLETED);
    }
}
