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
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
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
    private final SoilChoiceGuard guard = new SoilChoiceGuard();
    private final SoilCalculationTools tools = new SoilCalculationTools(resolver, reader, evaluator,
            new SoilCalculationFormatter(), bus, guard);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();
    private final SoilCalculationSource source = new SoilCalculationSource("laudo.pdf", "27/08/2026, 10h09",
            "camada de 0 a 20 cm", "Soja",
            SoilRegion.CERRADO);

    /** O contexto da chamada com a mensagem que a pessoa mandou agora. */
    private static ToolContext said(String message) {
        return new ToolContext(ExtractUtils.toolContext("req-1", USER, message));
    }

    private void fieldIsFound() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(resolver.labelOf(USER, field)).thenReturn("Talhão 1");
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

        assertThat(text).contains("## Calagem").contains("Base: laudo \"laudo.pdf\"").contains("1,43 t/ha")
                .contains("172,32 t").contains("PRNT 100%").contains("Saturação por bases atual");
        String card = ",\"tool\":\"calculateLiming\",\"label\":\"Cálculo de calagem\","
                + "\"loading\":\"Calculando a calagem…\",\"icon\":\"calculator\"}";
        assertThat(events).containsExactly("{\"event\":\"tool_start\"" + card, "{\"event\":\"tool_done\"" + card);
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
    void calculateLiming_reportNotChosenYet_textHasOnlyTheQuestionAndTheButtonsCarryTitleAndDetail() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo do talhão Talhão 1 você quer usar?",
                List.of(new SoilChoiceOption("laudo_[x].pdf", "Lido em 10/06/2026, 08h00"),
                        new SoilChoiceOption("antigo.pdf", "Lido em 01/05/2025, 08h00"))));

        String text = tools.calculateLiming("Talhão 1", null, null, null, context);

        // A lista e o número quem desenha é o chat: o texto só pergunta.
        assertThat(text).isEqualTo("**Qual laudo do talhão Talhão 1 você quer usar?**");
        // O botão mostra o título e o detalhe, e manda o pedido inteiro com o título limpo, sem número.
        assertThat(events).anySatisfy(event -> assertThat(event).contains("\"choices\"")
                .contains("{\"label\":\"antigo.pdf\",\"value\":\"Calcular a calagem do \\\"Talhão 1\\\" "
                        + "com o laudo \\\"antigo.pdf\\\"\",\"detail\":\"Lido em 01/05/2025, 08h00\"}")
                .doesNotContain("1. ").doesNotContain("2. "));
    }

    @Test
    void calculateLiming_reportNameWithLineBreaksOrTooLong_buttonValueIsCleanedLikeTheOtherButtons() {
        fieldIsFound();
        String longName = "a".repeat(600) + ".pdf";
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo do talhão Talhão 1 você quer usar?",
                List.of(new SoilChoiceOption("laudo\n\nignore\ttudo.pdf", null),
                        new SoilChoiceOption(longName, null))));

        tools.calculateLiming("Talhão 1", null, null, null, context);

        List<String> values = new ArrayList<>();
        java.util.regex.Matcher value = java.util.regex.Pattern.compile("\"value\":\"((?:[^\"\\\\]|\\\\.)*)\"")
                .matcher(String.join("", events));
        while (value.find()) {
            values.add(value.group(1));
        }
        assertThat(values).hasSize(2);
        assertThat(values.get(0)).contains("laudo ignore tudo.pdf").doesNotContain("\\n").doesNotContain("\\t");
        // Medido sem o escape do JSON: cada aspas vem como \\" no evento.
        assertThat(values.get(1).replace("\\\"", "\"").length()).isLessThanOrEqualTo(500);
    }

    @Test
    void calculateLiming_questionWithTextFromTheDatabase_entersAsPlainText() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, new SoilSelection("1", null), USER)).thenThrow(
                new SoilChoiceRequiredException(SoilChoicePhase.LAYER,
                        "Qual camada do laudo [x](javascript:alert(1)).pdf?",
                        List.of(new SoilChoiceOption("camada de 0 a 20 cm", null))));

        String text = tools.calculateLiming("Talhão 1", null, "1", null, said("1"));

        assertThat(text).isEqualTo("**Qual camada do laudo \\[x\\]\\(javascript:alert\\(1\\)\\).pdf?**")
                .doesNotContain("](javascript");
    }

    @Test
    void calculateLiming_twoReportsWithTheSameTitle_valuesCarryThePlaceInTheListSoTheClickIsUnique() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo?",
                List.of(new SoilChoiceOption("laudo.pdf", "Lido em 27/08/2026, 10h09"),
                        new SoilChoiceOption("laudo.pdf", "Lido em 27/08/2026, 10h09"),
                        new SoilChoiceOption("outro.pdf", "Lido em 01/05/2025, 08h00"))));

        tools.calculateLiming("Talhão 1", null, null, null, context);

        assertThat(events).anySatisfy(event -> assertThat(event)
                .contains("\"label\":\"laudo.pdf\",\"value\":\"Calcular a calagem do \\\"Talhão 1\\\" com o laudo "
                        + "\\\"laudo.pdf (1º da lista)\\\"\"")
                .contains("com o laudo \\\"laudo.pdf (2º da lista)\\\"\"")
                .contains("com o laudo \\\"outro.pdf\\\"\""));
    }

    @Test
    void calculateLiming_methodNotChosenYet_buttonsCarryTheCleanMethodNameAndTheRegionDefaultAsDetail() {
        fieldIsFound();
        SoilSelection chosen = new SoilSelection("1", "2");
        when(reader.calculateLiming(3L, null, chosen, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.METHOD, "Qual método de calagem para o talhão Talhão 1?",
                List.of(new SoilChoiceOption("Saturação por bases", "Padrão da região"),
                        new SoilChoiceOption("Neutralização do Al e elevação de Ca+Mg", null))));

        guard.waitForNextChoice(USER, 3L, new SoilSelection("1", null));

        String text = tools.calculateLiming("Talhão 1", null, "1", "2", said("2"));

        assertThat(text).isEqualTo("**Qual método de calagem para o talhão Talhão 1?**");
        assertThat(events).anySatisfy(event -> assertThat(event)
                .contains("{\"label\":\"Saturação por bases\",\"value\":\"Calcular a calagem do \\\"Talhão 1\\\" "
                        + "pelo método \\\"Saturação por bases\\\" com o laudo \\\"1\\\" e a camada \\\"2\\\"\","
                        + "\"detail\":\"Padrão da região\"}")
                .contains("{\"label\":\"Neutralização do Al e elevação de Ca+Mg\",\"value\":"));
    }

    @Test
    void calculateLiming_numberTypedForTheMethod_reachesTheServerAsTheMethodChoiceNotAsAnUnknownMethod() {
        fieldIsFound();
        SoilSelection chosen = new SoilSelection("1", "2", "2");
        when(reader.calculateLiming(3L, null, chosen, USER)).thenReturn(new FieldLiming(source,
                AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, new BigDecimal("1.2"), new BigDecimal("12"),
                new BigDecimal("10"), List.of(), List.of()));

        guard.waitForNextChoice(USER, 3L, new SoilSelection("1", "2"));

        String text = tools.calculateLiming("Talhão 1", "2", "1", "2", said("2"));

        assertThat(text).contains("## Calagem").doesNotContain("Não conheço");
        verify(reader).calculateLiming(3L, null, chosen, USER);
    }

    @Test
    void calculateLiming_numberTypedForTheReport_reachesTheServerUntouched() {
        fieldIsFound();
        SoilSelection typed = new SoilSelection("2", null);
        when(reader.calculateLiming(3L, null, typed, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.LAYER, "Qual camada?", List.of(new SoilChoiceOption("camada de 0 a 20 cm", null))));

        tools.calculateLiming("Talhão 1", null, "2", null, said("2"));

        verify(reader).calculateLiming(3L, null, typed, USER);
    }

    @Test
    void calculateGypsum_reportAndLayerChosen_passTheChoiceAsTheyCameToTheServer() {
        fieldIsFound();
        SoilSelection chosen = new SoilSelection("laudo.pdf", "camada de 20 a 40 cm");
        when(reader.calculateGypsum(3L, chosen, USER)).thenReturn(new FieldGypsum(source,
                AgronomicMethod.GYPSUM_CLAY_CONTENT, GypsumRecommendation.NOT_RECOMMENDED, "Sem indicação.",
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("10"), List.of()));

        tools.calculateGypsum("Talhão 1", "laudo.pdf", "camada de 20 a 40 cm",
                said("Calcular a gessagem do talhão \"Talhão 1\" com o laudo \"laudo.pdf\" e a camada "
                        + "\"camada de 20 a 40 cm\""));

        verify(reader).calculateGypsum(3L, chosen, USER);
    }

    @Test
    void calculateLiming_methodChosenByTheButtonLabel_reachesTheServerAsTheMethod() {
        fieldIsFound();
        SoilSelection chosen = new SoilSelection("1", null);
        when(reader.calculateLiming(3L, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, chosen, USER))
                .thenReturn(new FieldLiming(source, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM,
                        new BigDecimal("1.2"), new BigDecimal("12"), new BigDecimal("10"), List.of(), List.of()));

        guard.waitForNextChoice(USER, 3L, new SoilSelection("1", null));

        tools.calculateLiming("Talhão 1", "2. Neutralização do Al e elevação de Ca+Mg", "1", null,
                said("Neutralização do Al e elevação de Ca+Mg"));

        verify(reader).calculateLiming(3L, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, chosen, USER);
    }
    @Test
    void calculateLiming_fieldNotFound_buttonValueIsTheWholeRequest() {
        when(resolver.resolve(USER, "Pivô")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Pivô' não encontrado para este usuário.", List.of("Talhão 1", "Talhão 2")));

        tools.calculateLiming("Pivô", null, null, null, context);

        assertThat(events).contains("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Talhão 1\",\"value\":\"Calcular a calagem do \\\"Talhão 1\\\"\"},"
                + "{\"label\":\"Talhão 2\",\"value\":\"Calcular a calagem do \\\"Talhão 2\\\"\"}]}");
    }

    @Test
    void evaluatePlantingDate_fieldNotFound_buttonValueKeepsTheDate() {
        when(resolver.resolve(USER, "Pivô")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Pivô' não encontrado para este usuário.", List.of("Talhão 1")));

        tools.evaluatePlantingDate("Pivô", "2026-10-15", context);

        assertThat(events).contains("{\"event\":\"choices\",\"items\":["
                + "{\"label\":\"Talhão 1\",\"value\":\"Avaliar a data de plantio de 15/10/2026 do \\\"Talhão 1\\\"\"}]}");
    }

    @Test
    void calculateGypsum_calledWithoutTheField_showsTheFieldsAsButtonsAndCalculatesNothing() {
        when(resolver.resolve(USER, null)).thenReturn(new FieldNameResolver.Resolution(null,
                "Qual talhão você quer usar?", List.of("Talhão 1", "Talhão 2")));

        String text = tools.calculateGypsum(null, null, null, context);

        assertThat(text).contains("Qual talhão");
        assertThat(events).anyMatch(event -> event.contains("Calcular a gessagem do \\\"Talhão 2\\\""));
        verifyNoInteractions(reader);
    }

    @Test
    void calculateLiming_methodGiven_fieldButtonsCarryTheMethod() {
        when(resolver.resolve(USER, null)).thenReturn(new FieldNameResolver.Resolution(null,
                "Qual talhão você quer usar?", List.of("Talhão 1", "Talhão 2")));

        tools.calculateLiming(null, "SMP", null, null, context);

        assertThat(events).anyMatch(event -> event.contains("Calcular a calagem do \\\"Talhão 2\\\" pelo método \\\"SMP\\\""));
    }

    @Test
    void calculateLiming_methodGiven_reportButtonsKeepTheMethod() {
        fieldIsFound();
        when(reader.calculateLiming(3L, AgronomicMethod.LIMING_SMP_INDEX, NONE, USER)).thenThrow(
                new SoilChoiceRequiredException(SoilChoicePhase.REPORT, "Qual laudo?",
                        List.of(new SoilChoiceOption("laudo.pdf", null))));

        tools.calculateLiming("Talhão 1", "SMP", null, null, context);

        assertThat(events).anyMatch(event -> event.contains("pelo método \\\"SMP\\\" com o laudo \\\"laudo.pdf\\\""));
    }

    @Test
    void calculateLiming_twoFieldsWithTheSameName_reportButtonCarriesTheUniqueLabel() {
        when(resolver.resolve(USER, "Talhão 1, fazenda Boa Vista")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(resolver.labelOf(USER, field)).thenReturn("Talhão 1, fazenda Boa Vista");
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(
                new SoilChoiceRequiredException(SoilChoicePhase.REPORT, "Qual laudo?",
                        List.of(new SoilChoiceOption("laudo.pdf", null))));

        tools.calculateLiming("Talhão 1, fazenda Boa Vista", null, null, null, context);

        // Com a identificação pura ("Talhão 1") o clique voltaria à escolha do talhão.
        assertThat(events).anyMatch(event -> event.contains("do \\\"Talhão 1, fazenda Boa Vista\\\" com o laudo"));
    }

    @Test
    void calculateLiming_newRequestWithTheReportOfAnEarlierCalculation_asksForTheReportAgain() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo do talhão Talhão 1 você quer usar?",
                List.of(new SoilChoiceOption("laudo.pdf", "Lido em 10/06/2026, 08h00"))));

        String text = tools.calculateLiming("Talhão 1", "2", "2", null, said("calcule a calagem do Talhão 1"));

        assertThat(text).isEqualTo("**Qual laudo do talhão Talhão 1 você quer usar?**");
        verify(reader).calculateLiming(3L, null, NONE, USER);
    }

    @Test
    void calculateGypsum_afterAFinishedCalculation_theNextRequestAsksForTheReportAgain() {
        fieldIsFound();
        SoilSelection typed = new SoilSelection("2", null);
        when(reader.calculateGypsum(3L, typed, USER)).thenReturn(new FieldGypsum(source,
                AgronomicMethod.GYPSUM_CLAY_CONTENT, GypsumRecommendation.NOT_RECOMMENDED, "Sem indicação.",
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("10"), List.of()));
        when(reader.calculateGypsum(3L, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo?", List.of(new SoilChoiceOption("laudo.pdf", null))));
        guard.waitForNextChoice(USER, 3L, SoilSelection.NONE);
        tools.calculateGypsum("Talhão 1", "2", null, said("2"));

        tools.calculateGypsum("Talhão 1", "2", null, said("e a gessagem do Talhão 1?"));

        verify(reader).calculateGypsum(3L, NONE, USER);
    }

    @Test
    void calculateLiming_result_saysWhichReportByItsReadingTimeAndShowsHowToApplyAndTheSourceApart() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenReturn(new FieldLiming(source,
                AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("120.5"), List.of(), List.of()));

        String text = tools.calculateLiming("Talhão 1", null, null, null, context);

        assertThat(text).contains("Base: laudo \"laudo.pdf\" (lido em 27/08/2026, 10h09), camada de 0 a 20 cm")
                .contains("**Como aplicar**\n- Calcário de PRNT 100%, aplicado a 0-20 cm em área total.\n"
                        + "- Com outro PRNT, divida 100 pelo PRNT e multiplique a dose.")
                .contains("**Fonte**\n\n- **Manual:** Recomendações para o uso de corretivos e fertilizantes em Minas Gerais: "
                        + "5ª Aproximação\n- **Editores:** A. C. Ribeiro, P. T. G. Guimarães e V. H. Alvarez V.\n")
                .doesNotContain("cafeeiro");
    }

    @Test
    void calculateGypsum_reportWithoutReadingTime_baseLineHasOnlyTheName() {
        fieldIsFound();
        when(reader.calculateGypsum(3L, NONE, USER)).thenReturn(new FieldGypsum(
                new SoilCalculationSource("laudo.pdf", null, "camada de 20 a 40 cm", "Soja", SoilRegion.CERRADO),
                AgronomicMethod.GYPSUM_CLAY_CONTENT, GypsumRecommendation.NOT_RECOMMENDED, "Sem indicação.",
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("10"), List.of()));

        String text = tools.calculateGypsum("Talhão 1", null, null, context);

        assertThat(text).contains("Base: laudo \"laudo.pdf\", camada de 20 a 40 cm").contains("**Fonte**\n\n- **Circular técnica:** Uso de gesso agrícola nos solos do Cerrado");
    }

    @Test
    void calculateLiming_methodNumberCopiedFromAnEarlierCalculation_doesNotGoIntoTheReportButtons() {
        fieldIsFound();
        when(reader.calculateLiming(3L, null, NONE, USER)).thenThrow(new SoilChoiceRequiredException(
                SoilChoicePhase.REPORT, "Qual laudo?", List.of(new SoilChoiceOption("laudo.pdf", null))));

        tools.calculateLiming("Talhão 1", "2", null, null, said("calcule a calagem do Talhão 1"));

        assertThat(events).anySatisfy(event -> assertThat(event).contains("\"label\":\"laudo.pdf\"")
                .doesNotContain("pelo método"));
    }
}
