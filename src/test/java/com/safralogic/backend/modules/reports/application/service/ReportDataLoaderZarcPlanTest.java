package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;

/** O relatório pede o plano do ZARC pela fachada, com a data do plantio lançado (o mais antigo dos finalizados). */
class ReportDataLoaderZarcPlanTest {

    private static final String USER = "user-1";

    private final FarmReader farmFacade = mock(FarmReader.class);
    private final FarmFieldPageLister fieldFacade = mock(FarmFieldPageLister.class);
    private final CycleReader cycleFacade = mock(CycleReader.class);
    private final VisitPageLister visitFacade = mock(VisitPageLister.class);
    private final OperationPageLister operationFacade = mock(OperationPageLister.class);
    private final SeasonPlanLookup planLookup = mock(SeasonPlanLookup.class);
    private final ReportDataLoader loader = ReportDataLoaders.of(farmFacade, mock(FieldIdentificationReader.class),
            mock(ProducerReader.class), fieldFacade, cycleFacade, visitFacade, operationFacade, planLookup);

    private final GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L)
            .fieldIds(List.of(10L)).cycleId(5L).type(ReportType.FULL_SEASON).build();

    @BeforeEach
    void ownedData() {
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Fazenda Boa").build());
        when(fieldFacade.listFields(eq(1L), eq(USER), any()))
                .thenReturn(new PageImpl<>(List.of(Field.builder().id(10L).identification("T-01").build())));
        when(cycleFacade.findResult(5L, USER)).thenReturn(new CycleSeasonResult(
                Cycle.builder().id(5L).fieldId(10L).name("Safra 26/27").culture("Soja").build(), null));
        when(visitFacade.listByCycle(eq(5L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of()));
    }

    private static Operation operation(OperationType type, OperationStatus status, LocalDate date) {
        return Operation.builder().id(date.toEpochDay()).fieldId(10L).cycleId(5L).type(type).status(status).date(date)
                .build();
    }

    private void givenOperations(Operation... operations) {
        when(operationFacade.listByCycle(eq(5L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of(operations)));
    }

    @Test
    @DisplayName("O plantio lançado é o mais antigo dos plantios finalizados; pendente e outro tipo não contam")
    void load_completedPlantings_usaOMaisAntigoComoLaunched() {
        givenOperations(
                operation(OperationType.PLANTING, OperationStatus.COMPLETED, LocalDate.of(2026, 10, 20)),
                operation(OperationType.PLANTING, OperationStatus.COMPLETED, LocalDate.of(2026, 10, 18)),
                operation(OperationType.PLANTING, OperationStatus.PENDING, LocalDate.of(2026, 10, 1)),
                operation(OperationType.SPRAYING, OperationStatus.COMPLETED, LocalDate.of(2026, 9, 1)));
        when(planLookup.findSeasonPlan(5L, USER, LocalDate.of(2026, 10, 18)))
                .thenReturn(Optional.of(new ZarcSeasonPlan(20, "Grupo I", LocalDate.of(2026, 10, 15), null)));

        ReportData data = loader.load(request, USER);

        assertThat(data.launchedPlantingDate()).isEqualTo(LocalDate.of(2026, 10, 18));
        assertThat(data.zarcPlan().cultivarCycleLabel()).isEqualTo("Grupo I");
    }

    @Test
    @DisplayName("Sem plantio finalizado a data lançada é nula, e o plano é avaliado no dia previsto")
    void load_semCompletedPlanting_launchedDateFicaNula() {
        givenOperations(operation(OperationType.PLANTING, OperationStatus.PENDING, LocalDate.of(2026, 10, 1)));
        when(planLookup.findSeasonPlan(5L, USER, null)).thenReturn(Optional.empty());

        ReportData data = loader.load(request, USER);

        assertThat(data.launchedPlantingDate()).isNull();
        assertThat(data.zarcPlan()).isNull();
        verify(planLookup).findSeasonPlan(5L, USER, null);
    }

    @Test
    @DisplayName("O ZARC falhar não derruba o relatório: sai sem plano")
    void load_zarcFails_naoQuebraOReport() {
        givenOperations();
        when(planLookup.findSeasonPlan(any(), any(), any())).thenThrow(new IllegalStateException("fora do ar"));

        ReportData data = loader.load(request, USER);

        assertThat(data.zarcPlan()).isNull();
        assertThat(data.cycle().getId()).isEqualTo(5L);
    }
}
