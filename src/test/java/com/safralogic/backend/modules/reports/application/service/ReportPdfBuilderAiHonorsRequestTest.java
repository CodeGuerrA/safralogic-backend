package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

/**
 * O pedido (tipo, período, observação) vale também com a síntese da IA: o documento diz o que foi pedido e
 * traz a observação e o rodapé de páginas, como o relatório sem IA.
 */
class ReportPdfBuilderAiHonorsRequestTest {

    private static final String USER = "user-1";

    private final FarmReader farmFacade = mock(FarmReader.class);
    private final FarmFieldPageLister fieldFacade = mock(FarmFieldPageLister.class);
    private final FieldIdentificationReader fieldIdentification = mock(FieldIdentificationReader.class);
    private final CycleReader cycleFacade = mock(CycleReader.class);
    private final VisitPageLister visitFacade = mock(VisitPageLister.class);
    private final OperationPageLister operationFacade = mock(OperationPageLister.class);
    private final ReportDataLoader loader = ReportDataLoaders.of(farmFacade, fieldIdentification,
            mock(ProducerReader.class), fieldFacade, cycleFacade, visitFacade, operationFacade, mock(SeasonPlanLookup.class));
    private final ReportPdfBuilder builder = new ReportPdfBuilder(mock(StorageReadPort.class), Clock.systemUTC());

    @BeforeEach
    void ownedData() {
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Fazenda Boa").city("Sorriso")
                .state("MT").build());
        when(fieldFacade.listFields(eq(1L), eq(USER), any()))
                .thenReturn(new PageImpl<>(List.of(Field.builder().id(10L).identification("T-01").build())));
        when(cycleFacade.findResult(5L, USER)).thenReturn(new CycleSeasonResult(
                Cycle.builder().id(5L).fieldId(10L).name("Safra 25/26").culture("Soja").build(), null));
        when(visitFacade.listByCycle(eq(5L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of()));
        when(operationFacade.listByCycle(eq(5L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of()));
    }

    private String pdfText(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    @Test
    void typePeriodObservationAndPageFooter_appearInTheAiReport() throws Exception {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(5L)
                .type(ReportType.MANAGEMENT).periodStart(LocalDate.of(2026, 9, 1)).periodEnd(LocalDate.of(2026, 9, 30))
                .observation("Conferir a calagem antes do plantio").useAi(true).build();
        AiReportResponseDTO ai = AiReportResponseDTO.builder().farmSummary("Resumo da IA").build();

        String text = pdfText(builder.buildAiReport(request, loader.load(request, USER), ai));

        assertThat(text).contains("Relatório de Manejo");
        assertThat(text).contains("01/09/2026 até 30/09/2026");
        assertThat(text).contains("Conferir a calagem antes do plantio");
        assertThat(text).contains("Página 1 de 1");
        assertThat(text).contains("Resumo da IA");
    }

    @Test
    void loadingTheDataOfAnAiReport_listsTheFarmFieldsOnce_insteadOfOneQueryPerRequestedField() {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(5L)
                .type(ReportType.VISIT).useAi(true).build();

        loader.load(request, USER);

        verify(fieldFacade, times(1)).listFields(eq(1L), eq(USER), any());
        verify(fieldIdentification, never()).findFieldIdentification(any(), any());
    }
}
