package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * "Gerado em" sai no horário de Brasília, que é o do resto do sistema, e não no fuso da máquina: no contêiner
 * o fuso é UTC, e um relatório pedido às 22h de Brasília saía datado do dia seguinte, 01h.
 */
class ReportPdfBuilderGeneratedAtTest {

    /** 01:00 UTC de 10/11/2026 é 22:00 de 09/11/2026 em Brasília (UTC-3, sem horário de verão). */
    private static final Clock BRASILIA_AT_22H = Clock.fixed(Instant.parse("2026-11-10T01:00:00Z"),
            BrazilDateTime.ZONE);

    private final ReportPdfBuilder builder = new ReportPdfBuilder(mock(StorageReadPort.class), new ObjectMapper(),
            BRASILIA_AT_22H);

    private final GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L))
            .type(ReportType.VISIT).build();
    private final ReportData data = new ReportData(Farm.builder().id(1L).name("Fazenda Boa").city("Sorriso")
            .state("MT").build(), null, null, List.of(Field.builder().id(10L).identification("T-01").build()),
            List.of(), List.of());

    private String pdfText(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    @Test
    void plainReport_isStampedInBrasiliaTime() throws Exception {
        String text = pdfText(builder.buildReport(request, data));

        assertThat(text).contains("Gerado em: 09/11/2026 22:00");
    }

    @Test
    void aiReport_isStampedInBrasiliaTime() throws Exception {
        AiReportResponseDTO ai = AiReportResponseDTO.builder().farmSummary("Resumo").build();

        String text = pdfText(builder.buildAiReport(request, data, ai));

        assertThat(text).contains("Gerado em: 09/11/2026 22:00");
    }
}
