package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

/**
 * O relatório da safra completa mostra o resultado lançado (colheita e custo), com cada dado na sua linha,
 * e cita a fonte das fórmulas. Sem colheita, continua com a produtividade estimada.
 */
class ReportPdfBuilderSeasonResultTest {

    private final ReportPdfBuilder builder = new ReportPdfBuilder(mock(StorageReadPort.class), Clock.systemUTC());

    private final GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L)
            .fieldIds(List.of(10L)).cycleId(5L).type(ReportType.FULL_SEASON).build();

    private ReportData data(SeasonResult result) {
        return data(result, null);
    }

    private ReportData data(SeasonResult result, BigDecimal harvestedArea) {
        return new ReportData(Farm.builder().id(1L).name("Fazenda Boa").city("Sorriso").state("MT").build(), null,
                Cycle.builder().id(5L).fieldId(10L).name("Safra Soja 2025/26").culture("Soja")
                        .harvestedAreaHectares(harvestedArea).build(),
                List.of(Field.builder().id(10L).identification("T-01").area(BigDecimal.TEN).build()), List.of(),
                List.of(), result);
    }

    private String pdfText(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    @Test
    void theHarvestedSeasonShowsTheResultLineByLine() throws Exception {
        SeasonResult result = SeasonResult.calculate(new BigDecimal("15339.50"), 2, BigDecimal.TEN,
                new BigDecimal("500"), new BigDecimal("70"), null);

        String text = pdfText(builder.buildReport(request, data(result)));

        assertThat(text)
                .contains("Produtividade colhida: 50,00 sc/ha")
                .contains("Custo da safra: R$ 15.339,50")
                .contains("Custo por hectare: R$ 1.533,95")
                .contains("Operações sem custo: 2")
                .contains("Custo por saca: R$ 30,68")
                .contains("Receita bruta: R$ 35.000,00")
                .contains("Lucro operacional: R$ 19.660,50")
                .contains("Lucratividade: 56,17%")
                .contains("Embrapa Soja, Circular Técnica 102")
                .doesNotContain("Produtividade estimada");
    }

    @Test
    void withoutHarvestOrCost_theEstimateStaysAndNoEconomicLineIsPrinted() throws Exception {
        SeasonResult empty = SeasonResult.calculate(null, 0, BigDecimal.TEN, null, null, null);

        String text = pdfText(builder.buildReport(request, data(empty)));

        assertThat(text).contains("Produtividade estimada: Não informado")
                .doesNotContain("Custo da safra")
                .doesNotContain("Circular Técnica 102");
    }

    @Test
    void theCostPerHectareSaysWhichAreaItWasDividedBy_theHarvestedOneWhenThereIsHarvest() throws Exception {
        SeasonResult result = SeasonResult.calculate(new BigDecimal("170.00"), 0, new BigDecimal("100"),
                new BigDecimal("500"), new BigDecimal("70"), null);

        String text = pdfText(builder.buildReport(request, data(result, new BigDecimal("100"))));

        assertThat(text).contains("Custo por hectare: R$ 1,70").contains("Área da conta: 100 ha colhidos");
    }

    @Test
    void withoutHarvest_theAreaOfTheFieldIsTheBase() throws Exception {
        SeasonResult result = SeasonResult.calculate(new BigDecimal("170.00"), 0, new BigDecimal("120.5"), null, null, null);

        String text = pdfText(builder.buildReport(request, data(result)));

        assertThat(text).contains("Área da conta: 120,5 ha do talhão");
    }
}
