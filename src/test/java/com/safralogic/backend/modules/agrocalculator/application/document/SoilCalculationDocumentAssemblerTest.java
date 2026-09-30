package com.safralogic.backend.modules.agrocalculator.application.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;
import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * O documento do cálculo gravado (CALC-11): o snapshot com rótulos em pt-BR, na escala
 * gravada, para o PDF e o CSV. Oráculo: o snapshot real do SMP gravado na stack
 * (SMP 6,5, pH 6,0, PRNT 100, 120,5 ha → 1,10 t/ha e 132,55 t).
 */
class SoilCalculationDocumentAssemblerTest {

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private static Map<String, Object> step(String label, String result, String unit, String formula,
            String substitution, String reference) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("label", label);
        step.put("result", result == null ? null : d(result));
        step.put("unit", unit);
        step.put("formula", formula);
        step.put("substitution", substitution);
        step.put("reference", reference);
        return step;
    }

    private static SoilCalculation smp(List<String> assumptions, SoilReportOrigin origin) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("smpIndex", d("6.5"));
        input.put("targetPh", "PH_6_0");
        input.put("limestonePrnt", d("100"));
        input.put("areaHectares", d("120.5"));
        input.put("application", Map.of("incorporationDepthCm", d("20"), "coveredSurfacePercent", d("100")));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("steps", List.of(
                step("Dose da Tabela 5.2", "1.1", "t/ha (PRNT 100%)", "dose tabelada (índice SMP, pH em água desejado)",
                        "SMP 6,5 → linha 6,5; pH em água 6,0 → 1,1", "Tabela 5.2 (Manual RS/SC, 2016)"),
                step("Dose para o PRNT informado", "1.10", "t/ha", "NC = dose tabelada × f", "1,1 × 1 = 1,10",
                        "Manual RS/SC, 2016"),
                step("Total para a área", "132.55", "t", "Total = dose aplicada × área", "1,10 × 120,5 = 132,55",
                        null)));
        result.put("dosePerHectareTons", d("1.10"));
        result.put("totalTons", d("132.55"));
        result.put("lowBufferWarning", "Índice SMP acima de 6,3: a tabela pode subestimar a dose.");
        result.put("noTillWarning", null);
        return SoilCalculation.builder().id(10L).fieldId(1L).method(AgronomicMethod.LIMING_SMP_INDEX)
                .methodName("Calagem pelo índice SMP").formula("NC tabelada").source("Manual RS/SC, 2016")
                .input(input).result(result).assumptions(assumptions).reportOrigin(origin)
                .createdAt(LocalDateTime.of(2026, 9, 29, 14, 30)).build();
    }

    private final SoilCalculationDocumentAssembler assembler = new SoilCalculationDocumentAssembler();

    @Test
    void inputs_arePtBrLabelsWithTheirUnits() {
        SoilCalculationDocument document = assembler.assemble(smp(List.of("premissa"), null));

        assertThat(document.inputs()).containsExactly(
                new DocumentValue("Índice SMP", "6,5", null),
                new DocumentValue("pH em água desejado", "6,0", null),
                new DocumentValue("PRNT do calcário", "100", "%"),
                new DocumentValue("Área", "120,5", "ha"),
                new DocumentValue("Profundidade de incorporação (PF)", "20", "cm"),
                new DocumentValue("Superfície coberta (SC)", "100", "%"));
    }

    /* A escala gravada é a da recomendação: 1,10 t/ha, não 1,1. */
    @Test
    void results_keepTheSavedScale() {
        SoilCalculationDocument document = assembler.assemble(smp(List.of("premissa"), null));

        assertThat(document.results()).containsExactly(
                new DocumentValue("Dose de calcário a aplicar", "1,10", "t/ha"),
                new DocumentValue("Calcário para a área", "132,55", "t"));
    }

    @Test
    void tape_notesAndHeader_comeFromTheSnapshot() {
        SoilReportOrigin origin = new SoilReportOrigin(3L, 30L, "laudo.pdf", "Lab X", 0, 20, null, 0);
        SoilCalculationDocument document = assembler.assemble(smp(List.of("Premissa do dia"), origin));

        assertThat(document.steps()).hasSize(3);
        assertThat(document.steps().get(1).result()).isEqualTo("1,10");
        assertThat(document.steps().get(1).substitution()).isEqualTo("1,1 × 1 = 1,10");
        assertThat(document.steps().get(2).reference()).isNull();
        assertThat(document.notes()).containsExactly("Índice SMP acima de 6,3: a tabela pode subestimar a dose.");
        assertThat(document.assumptions()).containsExactly("Premissa do dia");
        assertThat(document.reportOrigin()).isEqualTo("laudo.pdf, Lab X, camada de 0 a 20 cm");
        assertThat(document.methodName()).isEqualTo("Calagem pelo índice SMP");
    }

    /* Gravado antes da CALC-11: o documento diz que não há, nunca inventa com o enum de hoje. */
    @Test
    void oldSnapshot_withoutAssumptionsOrOrigin_staysEmpty() {
        SoilCalculationDocument document = assembler.assemble(smp(null, null));

        assertThat(document.assumptions()).isNull();
        assertThat(document.reportOrigin()).isNull();
    }

    @Test
    void sampleCations_takeTheSampleUnit_andGypsumRecommendationIsReadable() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("clayContent", d("60"));
        input.put("clayUnit", "PERCENT");
        input.put("crop", "COFFEE");
        input.put("subsurfaceCalcium", d("0.3"));
        input.put("calciumUnit", "CMOLC_DM3");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recommendation", "RECOMMENDED");
        result.put("recommendationReason", "Cálcio de 3 mmolc/dm³ na subsuperfície.");
        result.put("dosePerHectareKg", d("3600"));
        SoilCalculation gypsum = SoilCalculation.builder().id(9L).method(AgronomicMethod.GYPSUM_BOLETIM_100)
                .input(input).result(result).build();

        SoilCalculationDocument document = assembler.assemble(gypsum);

        assertThat(document.inputs()).containsExactly(
                new DocumentValue("Argila (20–40 cm)", "60", "%"),
                new DocumentValue("Cultura", "Café", null),
                new DocumentValue("Cálcio em 20–40 cm", "0,3", "cmolc/dm³"));
        assertThat(document.results()).containsExactly(
                new DocumentValue("Gesso", "indicado", null),
                new DocumentValue("Dose de gesso a aplicar", "3.600", "kg/ha"));
        assertThat(document.notes()).containsExactly("Cálcio de 3 mmolc/dm³ na subsuperfície.");
    }

    /* Todo campo gravado de cada método tem rótulo: nada sai com o nome técnico no documento. */
    @ParameterizedTest
    @ValueSource(classes = { LimingRequirementDomainRequest.class, SmpLimingDomainRequest.class,
            AluminumCalciumMagnesiumLimingDomainRequest.class, GypsumRequirementDomainRequest.class,
            Boletim100GypsumDomainRequest.class, SoilSample.class, LimeApplication.class, ProductPrice.class })
    void everySavedInputField_hasALabel(Class<?> request) {
        Stream<String> names = Arrays.stream(request.getRecordComponents()).map(RecordComponent::getName);

        assertThat(names).allSatisfy(name -> assertThat(SnapshotLabels.isKnownInput(name))
                .as("rótulo de %s.%s", request.getSimpleName(), name).isTrue());
    }
}
