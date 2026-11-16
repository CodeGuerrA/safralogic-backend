package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort;

/**
 * Posse do laudo (SEC-01): o laudo é de quem é dono do talhão. A checagem do
 * talhão é a do FieldModuleFacade — a mesma dos cálculos do talhão —, e outro
 * usuário recebe "não encontrado", sem saber que o laudo existe.
 */
@ExtendWith(MockitoExtension.class)
class SoilAnalysisAccessGuardTest {

    @Mock private FindSoilAnalysisService findSoilAnalysisService;
    @Mock private SoilAnalysisFindPort findPort;
    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private CycleModuleFacade cycleModuleFacade;

    private SoilAnalysisAccessGuard guard;

    private final SoilAnalysis report = SoilAnalysis.builder().id(1L).fieldId(7L).objectKey("laudos/1.pdf").build();

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    @BeforeEach
    void setUp() {
        guard = new SoilAnalysisAccessGuard(findSoilAnalysisService, findPort, fieldModuleFacade, cycleModuleFacade);
    }

    @Test
    void owner_getsTheReport() {
        when(findSoilAnalysisService.execute(1L)).thenReturn(report);

        assertThat(guard.requireOwned(1L, "dono")).isSameAs(report);
        verify(fieldModuleFacade).findFieldById(7L, "dono");
    }

    @Test
    void anotherUser_isRefusedAsNotFound() {
        when(findSoilAnalysisService.execute(1L)).thenReturn(report);
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwned(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
    }

    /* O PDF é pedido pela chave do objeto: a chave precisa ser de um laudo do usuário. */
    @Test
    void pdfKey_ofAnotherUsersReport_isRefused() {
        when(findPort.findByObjectKey("laudos/1.pdf")).thenReturn(Optional.of(report));
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwnedByObjectKey("laudos/1.pdf", "outro"))
                .isInstanceOf(FarmNotFoundException.class);
    }

    @Test
    void pdfKey_thatIsNoReport_isNotFound() {
        when(findPort.findByObjectKey("qualquer/coisa.pdf")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guard.requireOwnedByObjectKey("qualquer/coisa.pdf", "dono"))
                .isInstanceOf(SoilAnalysisNotFoundException.class);
    }

    /* Ciclo não guarda dono: a posse, conferida pelo módulo de ciclos, é a do talhão dele. */
    @Test
    void cycle_isCheckedByTheCycleModule() {
        when(cycleModuleFacade.findById(5L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwnedCycle(5L, "outro")).isInstanceOf(FarmNotFoundException.class);
    }

    // ---- safra encerrada é só leitura: a posse vem antes (404), a recusa por safra depois (422) ----

    @Test
    void ownedWritable_ofAReportInAnActiveCycle_returnsIt() {
        SoilAnalysis inCycle = report.toBuilder().cycleId(5L).build();
        when(findSoilAnalysisService.execute(1L)).thenReturn(inCycle);

        assertThat(guard.requireOwnedWritable(1L, "dono")).isSameAs(inCycle);
        verify(cycleModuleFacade).requireWritable(5L, "dono");
    }

    @Test
    void ownedWritable_ofAReportInACompletedCycle_is422() {
        when(findSoilAnalysisService.execute(1L)).thenReturn(report.toBuilder().cycleId(5L).build());
        doThrow(ReadOnlyCycleFixture.refusal()).when(cycleModuleFacade).requireWritable(5L, "dono");

        assertThatThrownBy(() -> guard.requireOwnedWritable(1L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
    }

    @Test
    void ownedWritable_ofAnotherUsersReport_is404_andTheCycleIsNeverChecked() {
        when(findSoilAnalysisService.execute(1L)).thenReturn(report.toBuilder().cycleId(5L).build());
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwnedWritable(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(cycleModuleFacade);
    }

    @Test
    void ownedWritable_ofAReportWithoutCycle_isNotChecked() {
        when(findSoilAnalysisService.execute(1L)).thenReturn(report);

        assertThat(guard.requireOwnedWritable(1L, "dono")).isSameAs(report);
        verifyNoInteractions(cycleModuleFacade);
    }
}
