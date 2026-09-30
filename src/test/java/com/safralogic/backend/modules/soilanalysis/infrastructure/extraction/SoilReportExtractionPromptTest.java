package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** O prompt versionado (EXT-06): sem o changelog, sem chaves e com a regra dos cabeçalhos. */
class SoilReportExtractionPromptTest {

    private final String text = SoilReportExtractionPrompt.load().text();

    @Test
    void oCabecalhoDoArquivoNaoVaiAoModelo() {
        assertThat(text).startsWith("You read Brazilian soil analysis lab reports").doesNotContain("Changelog");
    }

    @Test
    void naoTemChave_porqueOStringTemplateATrataComoVariavel() {
        assertThat(text).doesNotContain("{").doesNotContain("}");
    }

    @Test
    void pedeOsCabecalhosAntesDosValores_eJuntaOQuebradoEmLinhas() {
        assertThat(text).contains("columnHeaders").contains("printed vertically").contains("never the\n  effective CTC");
    }

    @Test
    void pedeAPaginaEORotuloDeCadaLinha() {
        // EXT-05: para achar no PDF de onde veio cada linha.
        assertThat(text).contains("pageNumber").contains("sourceRowLabel");
    }

    @Test
    void osExemplosNaoRepetemOsNumerosDoDatasetOuro() {
        // AGROLAB tem K 94 e argila 420; os exemplos não podem ensinar a resposta do teste.
        assertThat(text).doesNotContain(" 94 ").doesNotContain("420");
    }
}
