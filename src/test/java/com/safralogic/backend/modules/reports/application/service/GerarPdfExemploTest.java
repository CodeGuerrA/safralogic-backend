package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/**
 * Caracterização do PDF de exemplo: protege a extração do paginador para uma classe
 * própria (CALC-11) — o texto e as páginas não podem mudar.
 */
class GerarPdfExemploTest {

    @Test
    void examplePdf_keepsItsTextAndSinglePage() throws Exception {
        byte[] pdf = new GerarPdf(null, null, null, null, null, null, null, null).gerarPdfExemplo();

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
            assertThat(new PDFTextStripper().getText(document))
                    .contains("Relatório de Teste")
                    .contains("Este é um PDF de teste gerado pelo SafraLogic.");
        }
    }
}
