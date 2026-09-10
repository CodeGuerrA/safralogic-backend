package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;

/**
 * Queda para imagem: quando nem o PDF normalizado é aceito, cada página vira
 * PNG e vai pela visão. Perde a camada de texto, mas passa.
 */
class PdfPageRendererTest {

    private final PdfPageRenderer renderer = new PdfPageRenderer();

    private static byte[] pdfCom(int paginas) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < paginas; i++) {
                doc.addPage(new PDPage());
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void renderPages_pdfDeTresPaginas_devolveTresPngs() throws Exception {
        List<byte[]> paginas = renderer.renderPages(pdfCom(3));

        assertThat(paginas).hasSize(3);
        // assinatura PNG: 89 50 4E 47
        assertThat(paginas.get(0)).startsWith((byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x47);
    }

    @Test
    void renderPages_pdfDeUmaPagina_devolveUmPng() throws Exception {
        assertThat(renderer.renderPages(pdfCom(1))).hasSize(1);
    }

    /** A API aceita no máximo 20 imagens por requisição. */
    @Test
    void renderPages_pdfMuitoLongo_paraNoLimiteDeImagensDaApi() throws Exception {
        List<byte[]> paginas = renderer.renderPages(pdfCom(25));

        assertThat(paginas).hasSize(PdfPageRenderer.MAX_PAGINAS);
    }

    @Test
    void renderPages_arquivoQueNaoEhPdf_lancaIllegalArgument() {
        assertThatThrownBy(() -> renderer.renderPages("nao e pdf".getBytes()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
