package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

/**
 * The PDF must show the operation type as the screen does ("Plantio"), never the
 * enum constant ("PLANTING").
 */
class ReportPdfBuilderOperationTypeLabelTest {

    private static final String USER = "user-1";

    @ParameterizedTest
    @EnumSource(value = ReportType.class, names = { "MANAGEMENT", "FULL_SEASON" })
    void should_PrintTheOperationTypeInPortuguese_when_ReportListsOperations(ReportType reportType)
            throws Exception {
        FarmReader farmFacade = mock(FarmReader.class);
        FarmFieldPageLister fieldFacade = mock(FarmFieldPageLister.class);
        OperationPageLister operationFacade = mock(OperationPageLister.class);
        VisitPageLister visitFacade = mock(VisitPageLister.class);

        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Fazenda Boa Vista").build());
        when(fieldFacade.listFields(eq(1L), eq(USER), any()))
                .thenReturn(new PageImpl<>(List.of(Field.builder().id(10L).identification("Gleba A").build())));
        when(operationFacade.listOperationsByField(eq(10L), eq(USER), any()))
                .thenReturn(new PageImpl<>(List.of(Operation.builder().id(5L).fieldId(10L)
                        .type(OperationType.PLANTING).date(LocalDate.of(2026, 10, 1)).build())));
        when(visitFacade.listByField(eq(10L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of()));

        ReportDataLoader loader = ReportDataLoaders.of(farmFacade, mock(FieldIdentificationReader.class),
                mock(ProducerReader.class), fieldFacade, mock(CycleReader.class), visitFacade, operationFacade, mock(SeasonPlanLookup.class));
        ReportPdfBuilder builder = new ReportPdfBuilder(mock(StorageReadPort.class), Clock.systemUTC());
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).type(reportType)
                .build();

        byte[] pdf = builder.buildReport(request, loader.load(request, USER));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Plantio").doesNotContain("PLANTING");
        }
    }
}
