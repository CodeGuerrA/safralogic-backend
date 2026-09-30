package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentStep;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * CSV do histórico do talhão (CALC-11): uma linha por valor, para a tabela dinâmica.
 * Excel em pt-BR: separador ";", vírgula decimal e UTF-8 com BOM; aspas e fim de linha
 * CRLF pela RFC 4180. Texto vindo de fora (nome do arquivo do laudo, laboratório lido
 * pela IA) que comece com =, +, - ou @ é neutralizado (OWASP, CSV Injection).
 */
class SoilCalculationCsvTest {

    private static SoilCalculationDocument document(String origin) {
        return new SoilCalculationDocument(10L, 1L, AgronomicMethod.LIMING_SMP_INDEX, "Calagem pelo índice SMP",
                "f", "s", List.of("premissa"), origin, LocalDateTime.of(2026, 9, 29, 14, 30),
                List.of(new DocumentValue("Índice SMP", "6,5", null)),
                List.of(new DocumentValue("Dose de calcário a aplicar", "1,10", "t/ha")),
                List.of(new DocumentStep("Dose da Tabela 5.2", "f", "s", "1,1", "t/ha (PRNT 100%)", "r"),
                        new DocumentStep("Indicação", "f", "s", null, null, "r")),
                List.of("Aviso com \"aspas\"; e ponto e vírgula"));
    }

    private static String csv(SoilCalculationDocument... documents) {
        return new String(new SoilCalculationCsv().write(List.of(documents)), StandardCharsets.UTF_8);
    }

    @Test
    void startsWithBom_andHeader_andUsesCrlf() {
        String text = csv(document("laudo.pdf, Lab X, camada de 0 a 20 cm"));

        assertThat(text).startsWith("﻿\"Data\";\"Cálculo\";\"Método\";\"Tipo\";\"Campo\";\"Valor\";\"Unidade\"\r\n");
    }

    @Test
    void oneLinePerValue_withTypes() {
        String text = csv(document("laudo.pdf, Lab X, camada de 0 a 20 cm"));

        assertThat(text)
                .contains("\"29/09/2026 14:30\";\"10\";\"Calagem pelo índice SMP\";\"origem\";\"Laudo de origem\";"
                        + "\"laudo.pdf, Lab X, camada de 0 a 20 cm\";\"\"\r\n")
                .contains("\"entrada\";\"Índice SMP\";\"6,5\";\"\"\r\n")
                .contains("\"resultado\";\"Dose de calcário a aplicar\";\"1,10\";\"t/ha\"\r\n")
                .contains("\"passo da fita\";\"Dose da Tabela 5.2\";\"1,1\";\"t/ha (PRNT 100%)\"\r\n")
                .contains("\"observação\";\"Observação\";\"Aviso com \"\"aspas\"\"; e ponto e vírgula\";\"\"\r\n")
                // Passo de decisão, sem número: não vira linha de valor vazio.
                .doesNotContain("\"Indicação\"");
    }

    @Test
    void formulaLikeText_isNeutralized_butNegativeNumbersAreKept() {
        String text = csv(document("=HYPERLINK(\"http://x\"), @Lab, camada de 0 a 20 cm"));

        assertThat(text).contains("\"'=HYPERLINK(\"\"http://x\"\"), @Lab, camada de 0 a 20 cm\"");
        assertThat(SoilCalculationCsv.cell("-0,5")).isEqualTo("\"-0,5\"");
        assertThat(SoilCalculationCsv.cell("-cmd")).isEqualTo("\"'-cmd\"");
        assertThat(SoilCalculationCsv.cell("+1")).isEqualTo("\"'+1\"");
    }

    @Test
    void typedValues_andOldCalculations_sayItInTheOriginRow() {
        SoilCalculationDocument typed = document(null);
        SoilCalculationDocument old = new SoilCalculationDocument(11L, 1L, AgronomicMethod.LIMING_SMP_INDEX, "Calagem",
                "f", "s", null, null, LocalDateTime.of(2026, 9, 1, 8, 0), List.of(), List.of(), List.of(), List.of());

        assertThat(csv(typed, old))
                .contains("\"Laudo de origem\";\"Teores digitados na calculadora, sem laudo vinculado\"")
                .contains("\"Laudo de origem\";\"Não registrado neste cálculo (gravado antes");
    }
}
