package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Os números do e-mail saem dos mesmos dados do PDF, por tipo de relatório. */
class ReportEmailSummaryServiceTest {

    private static final String USER = "ana";

    private final ReportDataLoader loader = mock(ReportDataLoader.class);
    private final ReportEmailSummaryService service = new ReportEmailSummaryService(loader);

    private Report report(ReportType type) {
        return Report.builder().id(1L).farmId(1L).fieldId(2L).cycleId(5L).type(type).build();
    }

    private List<String> labels(List<ReportHighlight> items) {
        return items.stream().map(ReportHighlight::label).toList();
    }

    @Test
    void visitReport_countsVisits_andShowsTheLatest() {
        Visit latest = Visit.builder().date(LocalDate.of(2026, 11, 10)).title("Vistoria").photos(List.of("a", "b"))
                .build();
        Visit older = Visit.builder().date(LocalDate.of(2026, 10, 1)).photos(List.of()).build();
        when(loader.load(any(), eq(USER))).thenReturn(
                new ReportData(null, null, null, List.of(), List.of(latest, older), List.of(), null));

        List<ReportHighlight> items = service.highlights(report(ReportType.VISIT), USER);

        assertThat(items).contains(new ReportHighlight("Visitas no período", "2"),
                new ReportHighlight("Última visita", "10/11/2026, Vistoria"),
                new ReportHighlight("Fotos registradas", "2"));
    }

    @Test
    void managementReport_countsOperations_andSumsTheArea() {
        Operation liming = Operation.builder().type(OperationType.LIMING).date(LocalDate.of(2026, 11, 3))
                .area(new BigDecimal("40.25")).build();
        Operation spraying = Operation.builder().type(OperationType.SPRAYING).date(LocalDate.of(2026, 10, 20))
                .area(new BigDecimal("80")).build();
        when(loader.load(any(), eq(USER))).thenReturn(
                new ReportData(null, null, null, List.of(), List.of(), List.of(liming, spraying), null));

        List<ReportHighlight> items = service.highlights(report(ReportType.MANAGEMENT), USER);

        assertThat(items).contains(new ReportHighlight("Operações no período", "2"),
                new ReportHighlight("Última operação", "Calagem, 03/11/2026"),
                new ReportHighlight("Área trabalhada", "120,3 ha"));
    }

    @Test
    void fullSeasonReport_showsTheSeason_andTheTotals() {
        Cycle cycle = Cycle.builder().name("Safra 25/26").culture("Soja").startDate(LocalDate.of(2025, 10, 1))
                .build();
        Field field = Field.builder().area(new BigDecimal("120.5")).build();
        when(loader.load(any(), eq(USER))).thenReturn(
                new ReportData(null, null, cycle, List.of(field), List.of(Visit.builder().build()), List.of(), null));

        List<ReportHighlight> items = service.highlights(report(ReportType.FULL_SEASON), USER);

        assertThat(labels(items)).containsExactly("Safra", "Período da safra", "Visitas", "Operações",
                "Área do talhão");
        assertThat(items).contains(new ReportHighlight("Safra", "Safra 25/26, Soja"),
                new ReportHighlight("Período da safra", "01/10/2025 a em andamento"),
                new ReportHighlight("Área do talhão", "120,5 ha"));
    }

    @Test
    void usesTheReportScope_notAnythingFromTheClient() {
        when(loader.load(any(), eq(USER))).thenReturn(
                new ReportData(null, null, null, List.of(), List.of(), List.of(), null));

        service.highlights(report(ReportType.VISIT), USER);

        org.mockito.ArgumentCaptor<GenerateReportDomainRequest> request = org.mockito.ArgumentCaptor
                .forClass(GenerateReportDomainRequest.class);
        org.mockito.Mockito.verify(loader).load(request.capture(), eq(USER));
        assertThat(request.getValue().getFieldIds()).isEqualTo(List.of(2L));
        assertThat(request.getValue().getCycleId()).isEqualTo(5L);
        assertThat(Set.of(request.getValue().getFarmId())).containsExactly(1L);
    }
}
