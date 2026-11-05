package com.safralogic.backend.modules.soilanalysis.application.validator;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;

/** O laudo é PDF de verdade (assinatura %PDF, com ou sem BOM UTF-8) e tem teto de 15 MB. */
class SoilAnalysisPdfValidatorTest {

    private final SoilAnalysisPdfValidator validator = new SoilAnalysisPdfValidator();

    private static MockMultipartFile pdf(byte[] bytes) {
        return new MockMultipartFile("file", "laudo.pdf", "application/pdf", bytes);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void acceptsAPdf() {
        assertThatCode(() -> validator.validate(pdf(bytes("%PDF-1.7\n...")))).doesNotThrowAnyException();
    }

    @Test
    void acceptsAPdfThatStartsWithAUtf8Bom() {
        // Existe laudo real assim: EF BB BF antes de %PDF.
        byte[] withBom = new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF, '%', 'P', 'D', 'F', '-', '1', '.', '4' };

        assertThatCode(() -> validator.validate(pdf(withBom))).doesNotThrowAnyException();
    }

    @Test
    void rejectsHtmlDeclaredAsPdf() {
        assertThatThrownBy(() -> validator.validate(pdf(bytes("<html><body>oi</body></html>"))))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class, e -> {
                    assertThat(e.getSoilAnalysisErrorCode()).isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Test
    void rejectsAnEmptyFile() {
        assertThatThrownBy(() -> validator.validate(pdf(new byte[0])))
                .isInstanceOf(SoilAnalysisBusinessException.class);
    }

    @Test
    void stillRejectsAnotherDeclaredContentType_evenWithPdfBytes() {
        MockMultipartFile file = new MockMultipartFile("file", "laudo.pdf", "text/plain", bytes("%PDF-1.7"));

        assertThatThrownBy(() -> validator.validate(file)).isInstanceOf(SoilAnalysisBusinessException.class);
    }

    @Test
    void acceptsUpToFifteenMegabytes_andRejectsAbove_with413() {
        byte[] atLimit = new byte[15 * 1024 * 1024];
        System.arraycopy(bytes("%PDF-"), 0, atLimit, 0, 5);
        byte[] aboveLimit = new byte[15 * 1024 * 1024 + 1];
        System.arraycopy(bytes("%PDF-"), 0, aboveLimit, 0, 5);

        assertThatCode(() -> validator.validate(pdf(atLimit))).doesNotThrowAnyException();
        assertThatThrownBy(() -> validator.validate(pdf(aboveLimit)))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class, e -> {
                    assertThat(e.getSoilAnalysisErrorCode()).isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_FILE_TOO_LARGE);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
                });
    }
}
