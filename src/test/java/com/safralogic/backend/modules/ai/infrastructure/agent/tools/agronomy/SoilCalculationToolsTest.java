package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationReader;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldGypsum;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldSoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LabeledAmount;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationSource;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationFormatter;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/**
 * Cálculos do solo pelo chat: o dono vem do servidor, o talhão se resolve só entre os dele, o texto vai direto à
 * pessoa e nenhuma falha técnica chega crua.
 */
class SoilCalculationToolsTest {

    private static final String USER = "kc-dono";
    private static final SoilSelection NONE = SoilSelection.NONE;

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final SoilCalculationReader reader = mock(SoilCalculationReader.class);
    private final PlantingEvaluator evaluator = mock(PlantingEvaluator.class);
    private final SoilCalculationTools tools = new SoilCalculationTools(resolver, reader, evaluator,
            new SoilCalculationFormatter(), bus);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();
    private final SoilCalculationSource source = new SoilCalculationSource("laudo.pdf", "camada de 0 a 20 cm", "Soja",
            SoilRegion.CERRADO);

    private void fieldIsFound() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
    }

    @Test
    void toolAnnotations_allFiveTools_answerDirectlyToTheUser() {
        List<String> names = new ArrayList<>();
        for (var method : SoilCalculationTools.class.getDeclaredMethods()) {
            Tool tool = method.getAnnotation(Tool.class);
            if (tool != null) {
                names.add(method.getName());
                assertThat(tool.returnDirect()).as(method.getName()).isTrue();
            }
        }
        assertThat(names).containsExactlyInAnyOrder("interpretSoilLayer", "recommendFertilization",
                "calculateLiming", "calculateGypsum", "evaluatePlantingDate");
    }

    @Test
    void calculateLiming_found_returnsTheServerNumbersWithTheirSource() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenReturn(new FieldLiming(source,
                AgronomicMethod.LIMING_BASE_SATURATION, new BigDecimal("1.43"), new BigDecimal("172.32"),
                new BigDecimal("120.5"), List.of(new LabeledAmount("Saturação por bases atual (V%)",
                        new BigDecimal("41.2"), "%")), List.of()));

        String text = tools.calculateLiming("Talhão 1", null, null, null, context);

        assertThat(text).contains("## Calagem").contains("Base: laudo laudo.pdf").contains("1,43 t/ha")
                .contains("172,32 t").contains("PRNT 100%").contains("Saturação por bases atual");
        assertThat(events).containsExactly("{\"event\":\"tool_start\",\"tool\":\"calculateLiming\"}",
                "{\"event\":\"tool_done\",\"tool\":\"calculateLiming\"}");
    }

    @Test
    void calculateLiming_methodNamed_isPassedAsTheEnumToTheReader() {
        fieldIsFound();
        when(reader.calculateLiming(3L, AgronomicMethod.LIMING_SMP_INDEX, NONE, USER)).thenReturn(new FieldLiming(source,
                AgronomicMethod.LIMING_SMP_INDEX, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.TEN, List.of(), List.of()));

        tools.calculateLiming("Talhão 1", "smp", null, null, context);

        verify(reader).calculateLiming(3L, AgronomicMethod.LIMING_SMP_INDEX, NONE, USER);
    }

    @Test
    void calculateLiming_unknownMethod_asksWithoutCalculating() {
        String text = tools.calculateLiming("Talhão 1", "MAGIC", null, null, context);

        assertThat(text).contains("Não conheço esse método");
        verifyNoInteractions(reader, resolver);
    }

    @Test
    void calculateGypsum_found_returnsDoseAndRecommendation() {
        fieldIsFound();
        when(reader.calculateGypsum(3L, NONE, USER)).thenReturn(new FieldGypsum(source, AgronomicMethod.GYPSUM_CLAY_CONTENT,
                GypsumRecommendation.RECOMMENDED, "Alumínio alto na camada de 20 a 40 cm.", new BigDecimal("2100"),
                new BigDecimal("253050"), new BigDecimal("120.5"), List.of()));

        String text = tools.calculateGypsum("Talhão 1", null, null, context);

        assertThat(text).contains("## Gessagem").contains("Indicada").contains("2.100 kg/ha")
                .contains("253.050 kg");
    }

    @Test
    void interpretSoilLayer_found_listsTheClassesWithoutInventingOne() {
        fieldIsFound();
        when(reader.interpret(3L, NONE, USER)).thenReturn(new FieldSoilInterpretation(source, "Embrapa Cerrados", List.of(
                new FieldSoilInterpretation.AttributeClass("Cálcio", new BigDecimal("1.95"), "cmolc/dm3", "Médio", null),
                new FieldSoilInterpretation.AttributeClass("Enxofre", null, "mg/dm3", null,
                        "O laudo não traz o enxofre."))));

        String text = tools.interpretSoilLayer("Talhão 1", null, null, context);

        assertThat(text).contains("Médio").contains("O laudo não traz o enxofre.").contains("Embrapa Cerrados");
    }

    @Test
    void recommendFertilization_found_passesTheExpectedYieldAndShowsTheDoses() {
        fieldIsFound();
        when(reader.recommendFertilization(3L, new BigDecimal("60"), NONE, USER)).thenReturn(new FieldFertilization(source,
                "Embrapa Cerrados", "Soja", List.of(new FieldFertilization.Dose("P2O5", "Plantio",
                        new BigDecimal("80"), new BigDecimal("100"), "Fosfatada", null)), List.of("Sequeiro")));

        String text = tools.recommendFertilization("Talhão 1", new BigDecimal("60"), null, null, null, context);

        assertThat(text).contains("P2O5").contains("80 a 100").contains("Sequeiro");
    }

    @Test
    void recommendFertilization_unitInTons_goesToTheServerConversionAndNeverToTheBagsPath() {
        fieldIsFound();
        when(reader.recommendFertilizationInTons(3L, new BigDecimal("3.6"), NONE, USER)).thenReturn(new FieldFertilization(
                source, "Embrapa Cerrados", "Soja", List.of(new FieldFertilization.Dose("P2O5", "Plantio",
                        new BigDecimal("80"), new BigDecimal("100"), "Fosfatada", null)), List.of("Sequeiro")));

        String text = tools.recommendFertilization("Talhão 1", new BigDecimal("3.6"), " T/HA ", null, null, context);

        assertThat(text).contains("P2O5");
        verify(reader, never()).recommendFertilization(any(), any(), any(), any());
    }

    @Test
    void recommendFertilization_unitInBagsSpelledOut_usesTheBagsPath() {
        fieldIsFound();
        when(reader.recommendFertilization(3L, new BigDecimal("60"), NONE, USER)).thenReturn(new FieldFertilization(source,
                "Embrapa Cerrados", "Soja", List.of(), List.of()));

        tools.recommendFertilization("Talhão 1", new BigDecimal("60"), "sc/ha", null, null, context);

        verify(reader).recommendFertilization(3L, new BigDecimal("60"), NONE, USER);
    }

    @Test
    void recommendFertilization_unknownUnit_answersSafelyWithoutCalculating() {
        String text = tools.recommendFertilization("Talhão 1", new BigDecimal("60"), "arrobas", null, null, context);

        assertThat(text).contains("unidade de produtividade").contains("sc/ha").contains("t/ha");
        verifyNoInteractions(reader);
    }

    @Test
    void calculateGypsum_missingData_saysWhatIsMissingAndWhereToFixIt() {
        fieldIsFound();
        when(reader.calculateGypsum(3L, NONE, USER)).thenThrow(new SoilCalculationUnavailableException(
                "O laudo não tem a camada de 20 a 40 cm. Complete na revisão da análise de solo do talhão."));

        String text = tools.calculateGypsum("Talhão 1", null, null, context);

        assertThat(text).startsWith("Erro ao calcular a gessagem: ").contains("revisão da análise de solo");
    }

    @Test
    void calculateLiming_technicalFailure_neverReachesTheChatWithItsRawMessage() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER))
                .thenThrow(new IllegalStateException("could not execute statement [jdbc:postgresql://db-interno:5432]"));

        String text = tools.calculateLiming("Talhão 1", null, null, null, context);

        assertThat(text).isEqualTo("Erro ao calcular a calagem. Tente novamente em instantes.");
    }

    @Test
    void calculateGypsum_fieldOfAnotherPerson_isAnsweredAsNotFoundAndNothingIsCalculated() {
        when(resolver.resolve(USER, "Talhão do vizinho")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Talhão do vizinho' não encontrado para este usuário."));

        String text = tools.calculateGypsum("Talhão do vizinho", null, null, context);

        assertThat(text).contains("não encontrado");
        verifyNoInteractions(reader);
        verify(evaluator, never()).evaluate(any(), any(), any());
    }

    @Test
    void interpretSoilLayer_ambiguousName_offersTheFieldsAsButtons() {
        when(resolver.resolve(USER, "Pivô")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Pivô' não encontrado para este usuário.", List.of("Talhão 1", "Talhão 2")));

        String text = tools.interpretSoilLayer("Pivô", null, null, context);

        assertThat(text).contains("Qual talhão");
        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\"") && event.contains("Talhão 2"));
        verifyNoInteractions(reader);
    }

    @Test
    void calculateGypsum_anyCall_ownerComesFromTheServerContext() {
        fieldIsFound();
        when(reader.calculateGypsum(3L, NONE, USER)).thenThrow(new SoilCalculationUnavailableException("falta"));

        tools.calculateGypsum("Talhão 1", null, null, context);

        verify(reader).calculateGypsum(3L, NONE, USER);
    }

    @Test
    void evaluatePlantingDate_inWindow_showsDecendeAndRisk() {
        fieldIsFound();
        LocalDate date = LocalDate.of(2026, 10, 15);
        when(evaluator.evaluate(3L, USER, date)).thenReturn(new PlantingEvaluation(PlantingEvaluationStatus.IN_WINDOW,
                date, 28, 20, "Portaria 123/2026", "2026/27", 2, "Plantio direto", 1, false, null));

        String text = tools.evaluatePlantingDate("Talhão 1", "2026-10-15", context);

        assertThat(text).contains("15/10/2026").contains("dentro da janela").contains("risco de 20%");
    }

    @Test
    void evaluatePlantingDate_planMissing_sendsThePersonToTheSeasonTab() {
        fieldIsFound();
        LocalDate date = LocalDate.of(2026, 10, 15);
        when(evaluator.evaluate(3L, USER, date)).thenReturn(PlantingEvaluation.planMissing(date));

        String text = tools.evaluatePlantingDate("Talhão 1", "2026-10-15", context);

        assertThat(text).contains("grupo de cultivar").contains("(/talhoes/3?aba=safras)");
    }

    @Test
    void evaluatePlantingDate_soilDataMissing_saysWhereToFixIt() {
        fieldIsFound();
        LocalDate date = LocalDate.of(2026, 10, 15);
        when(evaluator.evaluate(3L, USER, date)).thenReturn(
                PlantingEvaluation.unavailable(date, PlantingWindowStatus.SOIL_DATA_MISSING, null, null));

        assertThat(tools.evaluatePlantingDate("Talhão 1", "2026-10-15", context))
                .contains("argila, silte e areia").contains("revise a análise de solo");
    }

    @Test
    void evaluatePlantingDate_invalidDate_asksAgainWithoutResolvingTheField() {
        String text = tools.evaluatePlantingDate("Talhão 1", "semana que vem", context);

        assertThat(text).contains("Não entendi a data");
        verifyNoInteractions(resolver, evaluator);
    }

    @Test
    void calculateGypsum_errorMessageWithMarkdownFromTheDatabase_entersAsPlainText() {
        fieldIsFound();
        when(reader.calculateGypsum(3L, NONE, USER)).thenThrow(new SoilCalculationUnavailableException(
                "O talhão [clique](javascript:x) não tem laudo."));

        assertThat(tools.calculateGypsum("Talhão 1", null, null, context)).doesNotContain("[clique](");
    }

    @Test
    void calculateGypsum_fieldNameFromTheModel_entersAsPlainTextNeverAsMarkdownLink() {
        when(resolver.resolve(USER, "x](javascript:alert(1))")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'x](javascript:alert(1))' não encontrado."));

        String text = tools.calculateGypsum("x](javascript:alert(1))", null, null, context);

        assertThat(text).doesNotContain("](javascript");
    }

    @Test
    void calculateLiming_reportNotChosenYet_showsTheListAndButtonsThatSendTheWholeRequest() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo do talhão Talhão 1 você quer usar?",
                List.of("1. laudo_[x].pdf, lido em 10/06/2026", "2. antigo.pdf, lido em 01/05/2025")));

        String text = tools.calculateLiming("Talhão 1", null, null, null, context);

        assertThat(text).contains("**Qual laudo do talhão Talhão 1 você quer usar?**")
                .contains("1. laudo\\_\\[x\\].pdf, lido em 10/06/2026")
                .contains("2. antigo.pdf, lido em 01/05/2025")
                .contains("responda com o número")
                .doesNotContain("t/ha");
        // O botão mostra o rótulo e manda o pedido inteiro, para o roteador saber do que se trata.
        assertThat(events).anySatisfy(event -> assertThat(event).contains("\"choices\"")
                .contains("\"label\":\"2. antigo.pdf, lido em 01/05/2025\"")
                .contains("Calcular a calagem do Talhão 1 com o laudo \\\"2. antigo.pdf, lido em 01/05/2025\\\""));
    }

    @Test
    void calculateGypsum_reportAndLayerChosen_passTheChoiceAsTheyCameToTheServer() {
        fieldIsFound();
        SoilSelection chosen = new SoilSelection("1. laudo.pdf, lido em 10/06/2026", "2");
        when(reader.calculateGypsum(3L, chosen, USER)).thenReturn(new FieldGypsum(source,
                AgronomicMethod.GYPSUM_CLAY_CONTENT, GypsumRecommendation.NOT_RECOMMENDED, "Sem indicação.",
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("10"), List.of()));

        tools.calculateGypsum("Talhão 1", "1. laudo.pdf, lido em 10/06/2026", "2", context);

        verify(reader).calculateGypsum(3L, chosen, USER);
    }

    @Test
    void calculateLiming_methodChosenByTheButtonLabel_reachesTheServerAsTheMethod() {
        fieldIsFound();
        SoilSelection chosen = new SoilSelection("1", null);
        when(reader.calculateLiming(3L, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, chosen, USER))
                .thenReturn(new FieldLiming(source, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM,
                        new BigDecimal("1.2"), new BigDecimal("12"), new BigDecimal("10"), List.of(), List.of()));

        tools.calculateLiming("Talhão 1", "2. Neutralização do Al e elevação de Ca+Mg", "1", null, context);

        verify(reader).calculateLiming(3L, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, chosen, USER);
    }
}
