package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/**
 * O e-mail conta a história do PDF anexado: com o carregador de verdade, uma visita lançada depois da geração
 * do relatório não entra na contagem.
 */
class ReportEmailSummaryCutoffTest {

    private static final String USER = "ana";

    private final VisitModuleFacade visitFacade = mock(VisitModuleFacade.class);
    private final FieldModuleFacade fieldFacade = mock(FieldModuleFacade.class);
    private final FarmModuleFacade farmFacade = mock(FarmModuleFacade.class);
    private final OperationModuleFacade operationFacade = mock(OperationModuleFacade.class);
    private final ReportEmailSummaryService service = new ReportEmailSummaryService(new ReportDataLoader(farmFacade,
            fieldFacade, mock(CycleModuleFacade.class), mock(ProducerModuleFacade.class), visitFacade,
            operationFacade, mock(SeasonPlanLookup.class)));

    @Test
    void aVisitAfterTheReportWasGenerated_isNotCounted() {
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).build());
        when(fieldFacade.listFields(eq(1L), eq(USER), any()))
                .thenReturn(new PageImpl<>(List.of(Field.builder().id(2L).build())));
        Visit before = Visit.builder().fieldId(2L).date(LocalDate.of(2026, 11, 10)).title("Vistoria").build();
        Visit sameDay = Visit.builder().fieldId(2L).date(LocalDate.of(2026, 11, 16)).build();
        Visit after = Visit.builder().fieldId(2L).date(LocalDate.of(2026, 11, 20)).build();
        when(visitFacade.listByField(eq(2L), any(), eq(USER)))
                .thenReturn(new PageImpl<>(List.of(after, sameDay, before)));
        when(operationFacade.listOperationsByField(eq(2L), eq(USER), any())).thenReturn(new PageImpl<>(List.of()));
        Report report = Report.builder().id(1L).farmId(1L).fieldId(2L).type(ReportType.VISIT)
                .createdAt(LocalDateTime.of(2026, 11, 16, 9, 0)).build();

        List<ReportHighlight> items = service.highlights(report, USER);

        assertThat(items).contains(new ReportHighlight("Dados até", "16/11/2026"),
                new ReportHighlight("Visitas no período", "2"));
    }
}
