package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfPageRenderer;

/**
 * Guardas de entrada do adapter. A chamada ao modelo em si não é exercitada
 * aqui: a API fluente do ChatClient não se presta a mock útil, e fingir que
 * sim daria falsa confiança. Quem prova a leitura real é o E2E com PDF.
 */
class SpringAiSoilReportExtractionAdapterTest {

    private final SpringAiSoilReportExtractionAdapter adapter =
            new SpringAiSoilReportExtractionAdapter(
                    mock(ChatClient.class), new PdfNormalizer(), new PdfPageRenderer());

    @Test
    void extract_emptyPdf_lancaIllegalArgument() {
        assertThatThrownBy(() -> adapter.extract(new byte[0]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vazio");
    }

    @Test
    void extract_nullPdf_lancaIllegalArgument() {
        assertThatThrownBy(() -> adapter.extract(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vazio");
    }
}
