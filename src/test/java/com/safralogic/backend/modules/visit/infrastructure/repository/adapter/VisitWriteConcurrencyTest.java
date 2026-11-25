package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.service.FinalizeVisitService;
import com.safralogic.backend.modules.visit.application.service.UpdateVisitService;
import com.safralogic.backend.modules.visit.application.service.VisitDiagnosticItemsResolver;
import com.safralogic.backend.modules.visit.application.service.VisitPhotoSyncService;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;

/**
 * Editar e finalizar a mesma visita ao mesmo tempo: cada serviço lia a visita sem trava e regravava a
 * entidade inteira, então a gravação mais lenta desfazia a da outra (a visita finalizada voltava a
 * aberta). Com a leitura travada e a gravação na mesma transação, o segundo espera o primeiro e relê.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, UpdateVisitService.class, FinalizeVisitService.class, VisitQueryAdapter.class, VisitPersistenceAdapter.class,
        VisitPersistenceMapperImpl.class, VisitDiagnosticItemPersistenceMapperImpl.class,
        AgriculturalLibraryPersistenceMapperImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class VisitWriteConcurrencyTest {

    @Autowired private UpdateVisitService updateService;
    @Autowired private FinalizeVisitService finalizeService;
    @Autowired private VisitPersistenceAdapter persistence;
    @Autowired private VisitQueryAdapter query;
    @Autowired private VisitRepository repository;
    @MockitoBean private VisitDiagnosticItemsResolver resolver;
    @MockitoBean private VisitPhotoSyncService photoSync;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        // A edição demora entre ler e gravar: alarga a janela em que a finalização passaria no meio.
        doAnswer(inv -> {
            Thread.sleep(200);
            return List.of();
        }).when(photoSync).sync(any(), any());
    }

    @Test
    void updateAndFinalizeAtTheSameTime_visitEndsFinalized_andNeverReopened() throws Exception {
        Visit visit = persistence.save(Visit.builder().fieldId(7L).cycleId(5L).title("Visita")
                .date(LocalDate.of(2026, 3, 21)).startTime(LocalTime.NOON).userId("ana")
                .status(VisitStatus.OPEN).build());
        AtomicInteger turn = new AtomicInteger();

        SyncTestSupport.sendConcurrently(2, () -> {
            if (turn.getAndIncrement() == 0) {
                try {
                    updateService.execute(new UpdateVisitDomainRequest(visit.getId(), "Editada", null, null, null,
                            null, List.of()), "ana");
                } catch (VisitBusinessException finalizedFirst) {
                    // finalizar ganhou a corrida: editar visita finalizada é recusado, o que é correto
                }
            } else {
                finalizeService.execute(new FinalizeVisitDomainRequest(visit.getId()));
            }
            return null;
        });

        assertThat(query.findById(visit.getId()).orElseThrow().getStatus()).isEqualTo(VisitStatus.FINALIZED);
    }
}
