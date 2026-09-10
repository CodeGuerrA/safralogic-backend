package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;

/**
 * Laudo de laboratório chega como vier: com BOM, com xref torto, com EOF
 * truncado. A API do modelo recusa qualquer um desses. Normalizar aqui é o que
 * permite aceitar PDF de qualquer laboratório.
 */
class PdfNormalizerTest {

    private final PdfNormalizer normalizer = new PdfNormalizer();

    private static byte[] pdfValido() throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] concat(byte[] prefixo, byte[] corpo) {
        byte[] r = new byte[prefixo.length + corpo.length];
        System.arraycopy(prefixo, 0, r, 0, prefixo.length);
        System.arraycopy(corpo, 0, r, prefixo.length, corpo.length);
        return r;
    }

    /** Caso real: o laboratório serviu o PDF com BOM UTF-8 antes do %PDF. */
    @Test
    void normalize_pdfComBomUtf8_devolvePdfQueComecaNoCabecalho() throws Exception {
        byte[] comBom = concat(new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF }, pdfValido());

        byte[] limpo = normalizer.normalize(comBom);

        assertThat(limpo).startsWith('%', 'P', 'D', 'F');
    }

    @Test
    void normalize_pdfComLixoAntesDoCabecalho_removeOLixo() throws Exception {
        byte[] sujo = concat("\n\n   ".getBytes(), pdfValido());

        assertThat(normalizer.normalize(sujo)).startsWith('%', 'P', 'D', 'F');
    }

    @Test
    void normalize_pdfComEofTruncado_reescreveEValida() throws Exception {
        byte[] original = pdfValido();
        byte[] truncado = new byte[original.length - 5];
        System.arraycopy(original, 0, truncado, 0, truncado.length);

        byte[] normalizado = normalizer.normalize(truncado);

        assertThat(normalizado).startsWith('%', 'P', 'D', 'F');
        assertThat(new String(normalizado).trim()).endsWith("%%EOF");
    }

    @Test
    void normalize_pdfJaValido_continuaLegivel() throws Exception {
        byte[] normalizado = normalizer.normalize(pdfValido());

        assertThat(normalizado).startsWith('%', 'P', 'D', 'F');
        assertThat(new String(normalizado).trim()).endsWith("%%EOF");
    }

    /**
     * Caso do laudo real: PDF com dicionário de criptografia (restrição de cópia,
     * sem senha de abertura). O PDFBox lê, mas recusa regravar até a segurança ser
     * removida — e sem regravar não há como mandar ao modelo.
     */
    @Test
    void normalize_pdfComRestricaoDeSeguranca_removeERegrava() throws Exception {
        byte[] protegido;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            AccessPermission permissoes = new AccessPermission();
            permissoes.setCanExtractContent(false);
            StandardProtectionPolicy politica =
                    new StandardProtectionPolicy("dono", "", permissoes);
            doc.protect(politica);
            doc.save(out);
            protegido = out.toByteArray();
        }

        byte[] normalizado = normalizer.normalize(protegido);

        assertThat(normalizado).startsWith('%', 'P', 'D', 'F');
        try (PDDocument relido = org.apache.pdfbox.Loader.loadPDF(normalizado)) {
            assertThat(relido.isEncrypted()).isFalse();
        }
    }

    @Test
    void normalize_semCabecalhoPdf_lancaComMensagemUtil() {
        assertThatThrownBy(() -> normalizer.normalize("isto nao e um pdf".getBytes()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("%PDF");
    }

    @Test
    void normalize_arquivoVazio_lancaIllegalArgument() {
        assertThatThrownBy(() -> normalizer.normalize(new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
