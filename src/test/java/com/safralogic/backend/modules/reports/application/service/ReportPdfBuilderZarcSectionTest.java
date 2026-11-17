package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/** A seção "Zoneamento (ZARC)" do relatório da safra: um dado por linha, e uma linha só quando não há plano. */
class ReportPdfBuilderZarcSectionTest {

    private static final LocalDate PLANNED = LocalDate.of(2026, 10, 15);

    private final ReportPdfBuilder builder = new ReportPdfBuilder(mock(StorageReadPort.class), Clock.systemUTC());

    private final GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L)
            .fieldIds(List.of(10L)).cycleId(5L).type(ReportType.FULL_SEASON).build();

    private ReportData data(ZarcSeasonPlan plan, LocalDate launched) {
        return new ReportData(Farm.builder().id(1L).name("Fazenda Boa").city("Sorriso").state("MT").build(), null,
                Cycle.builder().id(5L).fieldId(10L).name("Safra Soja 2026/27").culture("Soja").build(),
                List.of(Field.builder().id(10L).identification("T-01").area(BigDecimal.TEN).build()), List.of(),
                List.of(), null, plan, launched);
    }

    private String pdfText(ReportData data) throws Exception {
        try (PDDocument document = Loader.loadPDF(builder.buildReport(request, data))) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static ZarcSeasonPlan plan(PlantingEvaluationStatus status, int risk, boolean assumed) {
        return new ZarcSeasonPlan(20, "Grupo I", PLANNED, new PlantingEvaluation(status, PLANNED, 29, risk,
                "Port.398_de_11-11-2026", "2026/2027", 20, "SEQUEIRO", 1, assumed, null));
    }

    @Test
    @DisplayName("Plano dentro da janela: grupo, plantio previsto e lançado, decêndio, risco, nível (assumido) e portaria")
    void build_planDentroDaWindow_mostraCadaDadoNaSuaLine() throws Exception {
        String text = pdfText(data(plan(PlantingEvaluationStatus.IN_WINDOW, 30, true), LocalDate.of(2026, 10, 18)));

        assertThat(text).contains("Zoneamento (ZARC)")
                .containsPattern("Grupo da cultivar\\s+Grupo I")
                .containsPattern("Plantio previsto\\s+15/10/2026")
                .containsPattern("Plantio lançado\\s+18/10/2026")
                .containsPattern("Decêndio\\s+29º do ano")
                .containsPattern("Risco\\s+30%")
                .containsPattern("Nível de manejo\\s+NM1 \\(assumido\\)")
                .containsPattern("Portaria\\s+Portaria 398, de 11/11/2026");
    }

    @Test
    @DisplayName("Data fora da janela: o risco diz 'Fora da janela', nível escolhido não leva '(assumido)', e sem plantio lançado a linha some")
    void build_planForaDaWindow_informaOutOfWindow() throws Exception {
        String text = pdfText(data(plan(PlantingEvaluationStatus.OUT_OF_WINDOW, 0, false), null));

        assertThat(text).containsPattern("Risco\\s+Fora da janela")
                .containsPattern("Nível de manejo\\s+NM1")
                .doesNotContain("(assumido)")
                .doesNotContain("Plantio lançado");
    }

    @Test
    @DisplayName("Plano sem janela para o talhão: diz que não há janela, sem inventar decêndio nem risco")
    void build_windowUnavailable_informaSemInventarNumbers() throws Exception {
        ZarcSeasonPlan plan = new ZarcSeasonPlan(20, "Grupo I", PLANNED,
                PlantingEvaluation.unavailable(PLANNED, PlantingWindowStatus.MUNICIPALITY_NOT_FOUND, "SEQUEIRO", 20));

        String text = pdfText(data(plan, null));

        assertThat(text).containsPattern("Risco\\s+Sem janela do ZARC para o talhão").doesNotContain("Decêndio");
    }

    @Test
    @DisplayName("Sem plano e sem plantio: uma linha diz que a safra não tem plano do ZARC")
    void build_semPlanESemPlanting_mostraUmaLine() throws Exception {
        String text = pdfText(data(null, null));

        assertThat(text).contains("A safra não tem plano de plantio do ZARC.").doesNotContain("Portaria");
    }

    @Test
    @DisplayName("Plantio lançado sem plano: mostra a data e diz que não foi conferido")
    void build_plantingSemPlan_informaNotChecked() throws Exception {
        String text = pdfText(data(null, LocalDate.of(2026, 10, 18)));

        assertThat(text).containsPattern("Plantio lançado\\s+18/10/2026")
                .contains("o plantio não foi conferido com a janela");
    }

    @Test
    @DisplayName("Portaria fora do formato da tábua sai como veio, e sem portaria sai o travessão")
    void ordinanceLabel_outroFormatoOuVazio_naoInventa() {
        assertThat(ReportPdfBuilder.ordinanceLabel("Portaria SPA/MAPA nº 1")).isEqualTo("Portaria SPA/MAPA nº 1");
        assertThat(ReportPdfBuilder.ordinanceLabel(null)).isEqualTo("—");
        assertThat(ReportPdfBuilder.ordinanceLabel("Port.0200_de_03-07-2026")).isEqualTo("Portaria 200, de 03/07/2026");
    }
}
