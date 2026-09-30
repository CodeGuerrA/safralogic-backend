package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentStep;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * PDF da recomendação (CALC-11): identificação, resultado, entradas, fita completa,
 * premissas e bloco do responsável técnico com título e CREA (Lei 5.194/1966, art. 14).
 * Sai do documento gravado; nada é recalculado.
 */
class SoilCalculationPdfTest {

    private static SoilCalculationDocument document(List<String> assumptions, String origin) {
        return new SoilCalculationDocument(10L, 1L, AgronomicMethod.LIMING_SMP_INDEX, "Calagem pelo índice SMP",
                "NC = dose tabelada × f", "CQFS-RS/SC. Manual de calagem e adubação. 11. ed., 2016.", assumptions,
                origin, LocalDateTime.of(2026, 9, 29, 14, 30),
                List.of(new DocumentValue("Índice SMP", "6,5", null), new DocumentValue("PRNT do calcário", "100", "%")),
                List.of(new DocumentValue("Dose de calcário a aplicar", "1,10", "t/ha"),
                        new DocumentValue("Calcário para a área", "132,55", "t")),
                List.of(new DocumentStep("Dose da Tabela 5.2", "dose tabelada (índice SMP, pH em água desejado)",
                        "SMP 6,5 → linha 6,5; pH em água 6,0 → 1,1", "1,1", "t/ha (PRNT 100%)",
                        "Tabela 5.2 (Manual RS/SC, 2016)"),
                        new DocumentStep("Total para a área", "Total = dose aplicada × área", "1,10 × 120,5 = 132,55",
                                "132,55", "t", null)),
                List.of("Índice SMP acima de 6,3: a tabela pode subestimar a dose."));
    }

    private static SoilCalculationPdf.Header header() {
        return new SoilCalculationPdf.Header("José Pereira", "Fazenda Boa Vista", "Uberaba/MG", "Talhão 01",
                "120,5 ha", "Soja", "Carlos Garcia", LocalDateTime.of(2026, 9, 30, 9, 15));
    }

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument loaded = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(loaded);
        }
    }

    @Test
    void recommendation_hasEverySectionOfTheSavedCalculation() throws Exception {
        String text = text(new SoilCalculationPdf().generate(
                document(List.of("A dose da tabela vale para PRNT 100%."), "laudo.pdf, Lab X, camada de 0 a 20 cm"),
                header()));

        assertThat(text)
                .contains("Calagem pelo índice SMP")
                .contains("Cálculo nº 10, gravado em 29/09/2026 às 14:30")
                .contains("José Pereira").contains("Fazenda Boa Vista, Uberaba/MG").contains("Talhão 01")
                .contains("laudo.pdf, Lab X, camada de 0 a 20 cm")
                .contains("Dose de calcário a aplicar").contains("1,10 t/ha").contains("132,55 t")
                .contains("Índice SMP acima de 6,3")
                .contains("PRNT do calcário").contains("100%")
                .contains("1. Dose da Tabela 5.2").contains("SMP 6,5 → linha 6,5; pH em água 6,0 → 1,1")
                .contains("Tabela 5.2 (Manual RS/SC, 2016)")
                .contains("2. Total para a área").contains("1,10 × 120,5 = 132,55")
                .contains("A dose da tabela vale para PRNT 100%.")
                .contains("CQFS-RS/SC. Manual de calagem e adubação. 11. ed., 2016.")
                .contains("Emitido por Carlos Garcia")
                .contains("CREA nº / UF").contains("Nome e título profissional").contains("ART nº (se houver)")
                .contains("Lei 5.194/1966, art. 14")
                .contains("Página 1 de");
    }

    /* Gravado antes da CALC-11: o PDF diz que não há, e não usa as premissas de hoje. */
    @Test
    void oldCalculation_saysWhatWasNotRecorded() throws Exception {
        String text = text(new SoilCalculationPdf().generate(document(null, null), header()));

        assertThat(text).contains("Não registradas neste cálculo")
                .contains("Não registrado neste cálculo");
    }

    @Test
    void typedValues_sayThereIsNoLinkedReport() throws Exception {
        String text = text(new SoilCalculationPdf().generate(document(List.of("premissa"), null), header()));

        assertThat(text).contains("Teores digitados na calculadora, sem laudo vinculado");
    }
}
