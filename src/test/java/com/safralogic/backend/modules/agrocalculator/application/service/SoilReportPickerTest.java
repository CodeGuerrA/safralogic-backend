package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.application.service.SoilReportPicker.Depth;
import com.safralogic.backend.modules.agrocalculator.application.service.SoilReportPicker.Picked;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceToken;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisRecordReader;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

/**
 * As fases da escolha do laudo e da camada, na ordem da calculadora da tela: o laudo sempre é escolhido, a camada só
 * quando há mais de uma do talhão na profundidade da conta; só o laudo é isolado.
 */
@ExtendWith(MockitoExtension.class)
class SoilReportPickerTest {

    private static final String USER = "agronomo-1";
    private static final Field FIELD = Field.builder().id(1L).identification("Talhão 1").build();

    @Mock private SoilAnalysisRecordReader soilAnalysisFacade;

    private SoilReportPicker picker;

    @BeforeEach
    void setUp() {
        picker = new SoilReportPicker(soilAnalysisFacade);
    }

    private static SoilAnalysisLayer layer(long id, long reportId, int row, Integer from, Integer to) {
        return SoilAnalysisLayer.builder().id(id).soilAnalysisId(reportId).rowIndex(row).depthFromCm(from)
                .depthToCm(to).calcium(new BigDecimal("1.95")).consistencyStatus(ConsistencyStatus.OK).build();
    }

    private static SoilAnalysis report(long id, String file, LocalDateTime createdAt, ExtractionStatus status) {
        return SoilAnalysis.builder().id(id).fieldId(1L).fileName(file).createdAt(createdAt)
                .extractionStatus(status).build();
    }

    private static SoilAnalysis read(long id, String file, LocalDateTime createdAt) {
        return report(id, file, createdAt, ExtractionStatus.EXTRACTED);
    }

    private void reports(SoilAnalysis... reports) {
        when(soilAnalysisFacade.listByField(eq(1L), any(Pageable.class), eq(USER)))
                .thenReturn(new PageImpl<>(List.of(reports)));
    }

    private void layers(long reportId, SoilAnalysisLayer... layers) {
        when(soilAnalysisFacade.listLayers(reportId, USER)).thenReturn(List.of(layers));
    }

    private static SoilSelection chose(String report, String layer) {
        return new SoilSelection(report, layer);
    }

    private static SoilChoiceOption option(String title, String detail) {
        return new SoilChoiceOption(title, detail);
    }

    private static SoilChoiceRequiredException choiceOf(Runnable call) {
        try {
            call.run();
        } catch (SoilChoiceRequiredException e) {
            return e;
        }
        throw new AssertionError("a escolha não foi pedida");
    }

    @Test
    void pick_fieldWithoutReadReport_saysToSendTheReport() {
        reports();

        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.ANY, SoilSelection.NONE))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("Talhão 1")
                .hasMessageContaining("ainda não tem laudo de solo lido");
    }

    @Test
    void pick_reportStillNotReadByTheExtraction_isNotOffered() {
        reports(report(14L, "x.pdf", null, ExtractionStatus.PENDING));

        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.ANY, SoilSelection.NONE))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("ainda não tem laudo de solo lido");
    }

    /** 07/12: o talhão chamado "Talhão 1" virava "Qual laudo do talhão Talhão 1"; o substantivo não se repete. */
    @Test
    void pick_fieldNamedWithTheNoun_asksWithoutRepeatingIt() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 6, 10, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        SoilChoiceRequiredException choice = choiceOf(() -> picker.pick(FIELD, USER, Depth.SURFACE, SoilSelection.NONE));

        assertThat(choice.question()).isEqualTo("Qual laudo do Talhão 1 você quer usar?");
    }

    @Test
    void pick_onlyOneReportAndNoChoice_stillAsksWhichReport() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 6, 10, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        SoilChoiceRequiredException choice = choiceOf(() -> picker.pick(FIELD, USER, Depth.SURFACE, SoilSelection.NONE));

        assertThat(choice.phase()).isEqualTo(SoilChoicePhase.REPORT);
        assertThat(choice.question()).contains("Talhão 1");
        assertThat(choice.options()).containsExactly(option("laudo.pdf", "Lido em 10/06/2026, 08h00"));
    }

    @Test
    void pick_reportList_isNumberedFromTheMostRecentAndUndatedComeLast() {
        reports(read(12L, "sem-data.pdf", null), read(13L, "antigo.pdf", LocalDateTime.of(2025, 5, 1, 8, 0)),
                report(14L, "novo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0), ExtractionStatus.REVIEWED));
        layers(12L, layer(31L, 12L, 0, 0, 20));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(choiceOf(() -> picker.pick(FIELD, USER, Depth.ANY, SoilSelection.NONE)).options())
                .containsExactly(option("novo.pdf", "Lido em 01/10/2026, 08h00"),
                        option("antigo.pdf", "Lido em 01/05/2025, 08h00"),
                        option("sem-data.pdf", "Sem data de leitura"));
    }

    @Test
    void pick_sameFileReadTwiceOnTheSameDay_detailsCarryTheTimeAndThePlaceInTheListChoosesTheRightOne() {
        reports(read(13L, "laudo.pdf", LocalDateTime.of(2026, 8, 27, 9, 5)),
                read(14L, "laudo.pdf", LocalDateTime.of(2026, 8, 27, 14, 30)));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(choiceOf(() -> picker.pick(FIELD, USER, Depth.SURFACE, SoilSelection.NONE)).options())
                .containsExactly(option("laudo.pdf", "Lido em 27/08/2026, 14h30"),
                        option("laudo.pdf", "Lido em 27/08/2026, 09h05"));
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo.pdf (2º da lista)", null))
                .report().getId()).isEqualTo(13L);
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo.pdf (1º da lista)", null))
                .report().getId()).isEqualTo(14L);
    }

    /**
     * O laço do clique: o rótulo de cada botão, mandado de volta como texto, acha exatamente aquele laudo, com dois
     * laudos de mesmo nome. O desempate é a hora da leitura, não a posição, que muda quando chega laudo novo; e nem
     * caixa nem acento importam.
     */
    @Test
    void pick_sameFileReadTwice_theTokenOfEachButtonSentBackAsText_picksThatReport_evenAfterTheOrderChanges() {
        reports(read(13L, "laudo-cerrado.pdf", LocalDateTime.of(2026, 8, 27, 9, 5)),
                read(14L, "laudo-cerrado.pdf", LocalDateTime.of(2026, 8, 27, 14, 30)));
        layers(13L, layer(21L, 13L, 0, 20, 40));
        layers(14L, layer(11L, 14L, 0, 20, 40));
        List<SoilChoiceOption> shown = choiceOf(
                () -> picker.pick(FIELD, USER, Depth.SUBSURFACE, SoilSelection.NONE)).options();
        String first = SoilChoiceToken.of(shown, 0);
        String second = SoilChoiceToken.of(shown, 1);

        assertThat(first).isEqualTo("laudo-cerrado.pdf, lido em 27/08/2026, 14h30");
        assertThat(second).isEqualTo("laudo-cerrado.pdf, lido em 27/08/2026, 09h05");
        assertThat(picker.pick(FIELD, USER, Depth.SUBSURFACE, chose(first, null)).report().getId()).isEqualTo(14L);
        assertThat(picker.pick(FIELD, USER, Depth.SUBSURFACE, chose(second, null)).report().getId()).isEqualTo(13L);
        assertThat(picker.pick(FIELD, USER, Depth.SUBSURFACE, chose(second.toUpperCase(), null)).report().getId())
                .isEqualTo(13L);

        // Chega um laudo novo, que fica em 1º: o botão antigo continua achando o mesmo laudo.
        reports(read(15L, "outro.pdf", LocalDateTime.of(2026, 11, 1, 8, 0)),
                read(13L, "laudo-cerrado.pdf", LocalDateTime.of(2026, 8, 27, 9, 5)),
                read(14L, "laudo-cerrado.pdf", LocalDateTime.of(2026, 8, 27, 14, 30)));
        layers(15L, layer(31L, 15L, 0, 20, 40));
        assertThat(picker.pick(FIELD, USER, Depth.SUBSURFACE, chose(second, null)).report().getId()).isEqualTo(13L);
    }

    /**
     * O laudo da aba do talhão sem a camada que a conta usa não some calado: a pergunta diz por que ele não entra, e
     * pedir por ele (pelo nome do arquivo, sem caixa) responde o motivo antes das opções que servem.
     */
    @Test
    void pick_gypsum_reportWithoutTheSubsurfaceLayer_isNamedWithTheReason_andChoosingItSaysWhy() {
        reports(read(13L, "laudo-real-laboratorio.pdf", LocalDateTime.of(2026, 8, 27, 9, 37)),
                read(14L, "laudo-cerrado.pdf", LocalDateTime.of(2026, 8, 27, 10, 9)));
        layers(13L, layer(21L, 13L, 0, 0, 20), layer(22L, 13L, 1, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20), layer(12L, 14L, 1, 20, 40));

        SoilChoiceRequiredException choice = choiceOf(
                () -> picker.pick(FIELD, USER, Depth.SUBSURFACE, SoilSelection.NONE));

        assertThat(choice.options()).extracting(SoilChoiceOption::title).containsExactly("laudo-cerrado.pdf");
        // O nome do arquivo vai entre aspas: "O laudo laudo-real-laboratorio.pdf" repetia a palavra (08/12/2026).
        assertThat(choice.question()).contains("O laudo \"laudo-real-laboratorio.pdf\" não entra: não tem a camada "
                + "de 20 a 40 cm, que a gessagem usa");
        SoilChoiceRequiredException asked = choiceOf(() -> picker.pick(FIELD, USER, Depth.SUBSURFACE,
                chose("LAUDO-REAL-LABORATORIO.PDF", null)));
        assertThat(asked.question()).startsWith("O laudo \"laudo-real-laboratorio.pdf\" não tem a camada de 20 a 40 "
                + "cm, que a gessagem usa.").doesNotContain("Não achei");
        assertThat(asked.options()).extracting(SoilChoiceOption::title).containsExactly("laudo-cerrado.pdf");
    }

    /** O laudo ainda não lido também é citado, em vez de sumir da lista. */
    @Test
    void pick_reportNotReadYet_isNamedInTheQuestion() {
        reports(report(12L, "novo.pdf", LocalDateTime.of(2026, 11, 1, 8, 0), ExtractionStatus.PENDING),
                read(14L, "laudo.pdf", LocalDateTime.of(2026, 8, 27, 10, 9)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(choiceOf(() -> picker.pick(FIELD, USER, Depth.SURFACE, SoilSelection.NONE)).question())
                .contains("O laudo \"novo.pdf\" não entra: a leitura do laudo ainda não terminou");
    }

    @Test
    void pick_sameFileReadInTheSameMinute_theTitleAloneDoesNotChooseButThePlaceInTheListDoes() {
        reports(read(13L, "laudo.pdf", LocalDateTime.of(2026, 8, 27, 10, 9, 5)),
                read(14L, "laudo.pdf", LocalDateTime.of(2026, 8, 27, 10, 9, 40)));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo.pdf (2º da lista)", null))
                .report().getId()).isEqualTo(13L);
        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo.pdf", null)))
                .isInstanceOf(SoilChoiceRequiredException.class);
        // O lugar de outro nome na lista não vale: o título tem de ser o da opção.
        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SURFACE, chose("outro.pdf (2º da lista)", null)))
                .isInstanceOf(SoilChoiceRequiredException.class);
        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo.pdf (9º da lista)", null)))
                .isInstanceOf(SoilChoiceRequiredException.class);
    }

    @Test
    void pick_numberTypedAfterTheList_choosesTheOptionInTheSamePlaceTheListShowedIt() {
        reports(read(12L, "sem-data.pdf", null), read(13L, "antigo.pdf", LocalDateTime.of(2025, 5, 1, 8, 0)),
                read(14L, "novo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(12L, layer(31L, 12L, 0, 0, 20));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));
        List<SoilChoiceOption> shown = choiceOf(
                () -> picker.pick(FIELD, USER, Depth.ANY, SoilSelection.NONE)).options();

        // A tela desenha 1, 2, 3 ao lado dos botões; a pessoa digita "2" e o servidor tem de achar a mesma opção.
        for (int number = 1; number <= shown.size(); number++) {
            assertThat(picker.pick(FIELD, USER, Depth.ANY, chose(String.valueOf(number), null)).report().getFileName())
                    .isEqualTo(shown.get(number - 1).title());
        }
    }

    @Test
    void pick_reportList_offersOnlyTheReportsWithTheLayerTheCalculationUses() {
        reports(read(13L, "antigo.pdf", LocalDateTime.of(2025, 5, 1, 8, 0)),
                read(14L, "novo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(13L, layer(21L, 13L, 0, 0, 20), layer(22L, 13L, 1, 20, 40));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(choiceOf(() -> picker.pick(FIELD, USER, Depth.SUBSURFACE, SoilSelection.NONE)).options())
                .containsExactly(option("antigo.pdf", "Lido em 01/05/2025, 08h00"));
    }

    @Test
    void pick_reportChosenByNumberOrByTheTitle_usesThatReport() {
        reports(read(13L, "antigo.pdf", LocalDateTime.of(2025, 5, 1, 8, 0)),
                read(14L, "novo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("2", null)).report().getFileName())
                .isEqualTo("antigo.pdf");
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo 2", null)).report().getFileName())
                .isEqualTo("antigo.pdf");
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("2. antigo.pdf", null))
                .report().getFileName()).isEqualTo("antigo.pdf");
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("antigo.pdf", null)).report().getFileName())
                .isEqualTo("antigo.pdf");
    }

    @Test
    void pick_titleOfAReportThatChangedPlace_winsOverTheNumberInFrontOfIt() {
        reports(read(13L, "antigo.pdf", LocalDateTime.of(2025, 5, 1, 8, 0)),
                read(14L, "novo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(13L, layer(21L, 13L, 0, 0, 20));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        // O laudo antigo era o 1 antes de chegar o novo: o título manda, não o número.
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("1. antigo.pdf", null))
                .report().getFileName()).isEqualTo("antigo.pdf");
    }

    @Test
    void pick_reportThatIsNotInTheList_asksAgainWithTheSameOptions() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 6, 10, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        SoilChoiceRequiredException choice = choiceOf(
                () -> picker.pick(FIELD, USER, Depth.SURFACE, chose("laudo-de-outra-pessoa.pdf", null)));

        assertThat(choice.phase()).isEqualTo(SoilChoicePhase.REPORT);
        assertThat(choice.question()).contains("Não achei esse laudo").doesNotContain("outra-pessoa");
        assertThat(choice.options()).containsExactly(option("laudo.pdf", "Lido em 10/06/2026, 08h00"));
        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SURFACE, chose("7", null)))
                .isInstanceOf(SoilChoiceRequiredException.class);
    }

    @Test
    void pick_oneLayerOfTheFieldAtTheDepth_isUsedWithoutAsking() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20), layer(12L, 14L, 1, 20, 40));

        Picked picked = picker.pick(FIELD, USER, Depth.SUBSURFACE, chose("1", null));

        assertThat(picked.layer().getId()).isEqualTo(12L);
        assertThat(picked.layerName()).isEqualTo("camada de 20 a 40 cm");
    }

    @Test
    void pick_moreThanOneLayerAndNoLayerChosen_asksWhichLayerAndMarksTheSurfaceOne() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(12L, 14L, 0, 20, 40), layer(11L, 14L, 1, 0, 20));

        SoilChoiceRequiredException choice = choiceOf(() -> picker.pick(FIELD, USER, Depth.ANY, chose("1", null)));

        assertThat(choice.phase()).isEqualTo(SoilChoicePhase.LAYER);
        assertThat(choice.question()).startsWith("Qual camada do laudo \"laudo.pdf\"");
        assertThat(choice.options()).containsExactly(option("camada de 20 a 40 cm", null),
                option("camada de 0 a 20 cm", "Recomendada"));
    }

    @Test
    void pick_layerChosenByNumberOrByTheButtonLabel_usesThatLayer() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(12L, 14L, 0, 20, 40), layer(11L, 14L, 1, 0, 20));

        assertThat(picker.pick(FIELD, USER, Depth.ANY, chose("1", "1")).layer().getId()).isEqualTo(12L);
        assertThat(picker.pick(FIELD, USER, Depth.ANY, chose("1", "2. camada de 0 a 20 cm (recomendada)"))
                .layer().getId()).isEqualTo(11L);
        assertThat(picker.pick(FIELD, USER, Depth.ANY, chose("1", "camada de 0 a 20 cm")).layer().getId())
                .isEqualTo(11L);
    }

    @Test
    void pick_twoSamplesOfTheFieldAtTheSurface_asksWhichSample() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20).toBuilder().sampleLabel("A1").fieldId(1L).build(),
                layer(12L, 14L, 1, 0, 20).toBuilder().sampleLabel("A2").fieldId(1L).build());

        SoilChoiceRequiredException choice = choiceOf(
                () -> picker.pick(FIELD, USER, Depth.SURFACE, chose("1", null)));

        assertThat(choice.options()).containsExactly(option("amostra A1, camada de 0 a 20 cm", null),
                option("amostra A2, camada de 0 a 20 cm", null));
        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("1", "amostra A2")).layer().getId())
                .isEqualTo(12L);
    }

    @Test
    void pick_surfaceDepthWithoutTheLayer_saysWhichLayerTheLimingUses() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(12L, 14L, 0, 20, 40));

        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SURFACE, SoilSelection.NONE))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("0 a 20 cm que a calagem usa")
                .hasMessageContaining("revisão da análise de solo");
    }

    @Test
    void pick_subsurfaceDepthWithoutTheLayer_saysWhichLayerTheGypsumUses() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SUBSURFACE, SoilSelection.NONE))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("20 a 40 cm que o gesso usa");
    }

    @Test
    void pick_multiSampleReportWithNoSampleLinkedToTheField_saysToLinkTheSample() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, null, null), layer(12L, 14L, 1, null, null));

        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.ANY, SoilSelection.NONE))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("ainda não foram ligadas a um talhão");
    }

    @Test
    void pick_chosenLayerOutOfTheReadingRange_asksToReviewTheLayerBeforeCalculating() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20).toBuilder().consistencyStatus(ConsistencyStatus.OUT_OF_RANGE).build());

        assertThatThrownBy(() -> picker.pick(FIELD, USER, Depth.SURFACE, chose("1", null)))
                .isInstanceOf(SoilCalculationUnavailableException.class)
                .hasMessageContaining("Revise a camada");
    }

    @Test
    void pick_layerWithoutConsistencyCheck_isAccepted() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20).toBuilder().consistencyStatus(ConsistencyStatus.NOT_POSSIBLE).build(),
                layer(12L, 14L, 1, 20, 40).toBuilder().consistencyStatus(null).build());

        assertThat(picker.pick(FIELD, USER, Depth.SURFACE, chose("1", null)).layer().getId()).isEqualTo(11L);
        assertThat(picker.pick(FIELD, USER, Depth.SUBSURFACE, chose("1", null)).layer().getId()).isEqualTo(12L);
    }

    @Test
    void pick_always_sendsTheUserOfTheTokenToTheReadOfTheReportsAndOfTheLayers() {
        reports(read(14L, "laudo.pdf", LocalDateTime.of(2026, 10, 1, 8, 0)));
        layers(14L, layer(11L, 14L, 0, 0, 20));

        picker.pick(FIELD, USER, Depth.SURFACE, chose("1", null));

        verify(soilAnalysisFacade).listByField(eq(1L), any(Pageable.class), eq(USER));
        verify(soilAnalysisFacade).listLayers(14L, USER);
    }
}
