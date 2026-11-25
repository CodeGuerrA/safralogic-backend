package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;

import tools.jackson.databind.json.JsonMapper;

/**
 * O teor decimal do laudo não pode mudar de escala no caminho do Jackson: "0.30" tem de continuar 0.30, e não 0.3,
 * nem 0.2999999999999999889. Os campos do laudo são todos {@link BigDecimal}, então o Jackson lê o texto do número
 * direto, sem passar por double; estes testes provam isso com o leitor real do adaptador (o
 * {@link BeanOutputConverter} do Spring AI) e com o mapper do Boot sem a chave {@code use-big-decimal-for-floats}.
 */
class SoilReportDecimalFidelityTest {

    private static final String REPORT = """
            {"labName":"Lab","reportDate":"2026-03-10","protocol":"P1","columnHeaders":["Ca"],
             "layers":[{"depthFromCm":0,"depthToCm":20,
               "calcium":{"value":5.40,"unit":"CMOLC_DM3"},
               "potassium":{"value":0.30,"unit":"CMOLC_DM3"},
               "phWater":5.50,"smpIndex":6.10,"phosphorus":12.3000,"organicMatter":0.1}]}""";

    @Test
    @DisplayName("Leitor do adaptador (BeanOutputConverter) mantém a escala decimal do laudo")
    void should_KeepDecimalScale_when_ReadByTheAdapterConverter() {
        ExtractedSoilReport report = new BeanOutputConverter<>(ExtractedSoilReport.class).convert(REPORT);

        assertScalesKept(report);
    }

    @Test
    @DisplayName("Mapper padrão do Boot, sem use-big-decimal-for-floats, mantém a escala decimal do laudo")
    void should_KeepDecimalScale_when_ReadByTheDefaultMapper() {
        ExtractedSoilReport report = JsonMapper.builder().build().readValue(REPORT, ExtractedSoilReport.class);

        assertScalesKept(report);
    }

    @Test
    @DisplayName("Gravar e ler de novo o laudo não muda nenhum número")
    void should_KeepNumbers_when_RoundTripped() {
        JsonMapper mapper = JsonMapper.builder().build();
        ExtractedSoilReport report = mapper.readValue(REPORT, ExtractedSoilReport.class);

        ExtractedSoilReport again = mapper.readValue(mapper.writeValueAsString(report), ExtractedSoilReport.class);

        assertThat(again).isEqualTo(report);
        assertScalesKept(again);
    }

    private static void assertScalesKept(ExtractedSoilReport report) {
        var layer = report.layers().get(0);
        assertThat(layer.calcium().value()).isEqualTo(new BigDecimal("5.40"));
        assertThat(layer.potassium().value()).isEqualTo(new BigDecimal("0.30"));
        assertThat(layer.phWater()).isEqualTo(new BigDecimal("5.50"));
        assertThat(layer.smpIndex()).isEqualTo(new BigDecimal("6.10"));
        assertThat(layer.phosphorus()).isEqualTo(new BigDecimal("12.3000"));
        assertThat(layer.organicMatter()).isEqualTo(new BigDecimal("0.1"));
    }
}
