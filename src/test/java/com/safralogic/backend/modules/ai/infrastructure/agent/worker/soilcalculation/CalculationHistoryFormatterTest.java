package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem.ResultValue;

/** O histórico de cálculos em Markdown: o resultado sai com o rótulo e a unidade em português, nunca a chave técnica. */
class CalculationHistoryFormatterTest {

    private final CalculationHistoryFormatter formatter = new CalculationHistoryFormatter();

    private static SoilCalculationHistoryItem item(boolean automatic, String origin, List<ResultValue> results) {
        return new SoilCalculationHistoryItem("Calagem por saturação por bases", "NC = (V2 - V1) x T / PRNT",
                "Boletim 100", origin, automatic, results, LocalDateTime.of(2026, 11, 20, 9, 30));
    }

    @Test
    void result_showsTheLabelTheValueAndTheUnit() {
        String text = formatter.history("Talhão 1", List.of(item(false, "laudo.pdf, 0 a 20 cm", List.of(
                new ResultValue("Dose de calcário a aplicar", "2,5", "t/ha"),
                new ResultValue("Gesso", "indicado", null)))));

        assertThat(text).contains("Histórico de cálculos", "Talhão 1", "Calagem por saturação por bases",
                "20/11/2026 09:30", "Teores de: laudo.pdf", "Boletim 100",
                "Resultado: Dose de calcário a aplicar: 2,5 t/ha; Gesso: indicado.");
    }

    @Test
    void result_neverShowsMoreThanSixValues() {
        List<ResultValue> many = List.of(new ResultValue("A", "1", null), new ResultValue("B", "2", null),
                new ResultValue("C", "3", null), new ResultValue("D", "4", null), new ResultValue("E", "5", null),
                new ResultValue("F", "6", null), new ResultValue("G", "7", null));

        String text = formatter.history("Talhão 1", List.of(item(false, null, many)));

        assertThat(text).contains("F: 6").doesNotContain("G: 7");
    }

    @Test
    void withoutResultValues_hasNoResultLine() {
        String text = formatter.history("Talhão 1", List.of(item(false, null, List.of())));

        assertThat(text).doesNotContain("Resultado:");
    }

    @Test
    void automaticDiagnosis_isFlagged() {
        assertThat(formatter.history("Talhão 1", List.of(item(true, null, List.of()))))
                .contains("gerado pelo diagnóstico automático do laudo");
    }

    @Test
    void empty_saysThereIsNothingYet_andHowToMakeTheFirstOne() {
        assertThat(formatter.history("Talhão 1", List.of()))
                .isEqualTo("O talhão Talhão 1 ainda não tem cálculos salvos. Para fazer o primeiro, peça, por exemplo: "
                        + "\"Quanto de calcário no talhão Talhão 1?\"");
    }

    @Test
    void textFromTheDatabase_isPlainText_neverMarkdown() {
        String text = formatter.history("Talhão *1*", List.of(item(false, "laudo [x](http://a.b)", List.of(
                new ResultValue("Dose *forte*", "2", "t/ha")))));

        assertThat(text).doesNotContain("[x](http").doesNotContain("*1*");
    }
}
