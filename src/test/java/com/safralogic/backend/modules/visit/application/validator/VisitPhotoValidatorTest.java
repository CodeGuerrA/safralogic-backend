package com.safralogic.backend.modules.visit.application.validator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitPhotoFormat;

/**
 * A foto é conferida pela assinatura dos bytes (o Content-Type vem do cliente e se falsifica),
 * nos formatos que o web (jpeg, png, webp) e o app enviam, e tem teto de 10 MB.
 */
class VisitPhotoValidatorTest {

    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F' };
    private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13 };
    private static final byte[] WEBP = { 'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ' };

    private final VisitPhotoValidator validator = new VisitPhotoValidator();

    private static MockMultipartFile file(String contentType, byte[] bytes) {
        return new MockMultipartFile("file", "foto.bin", contentType, bytes);
    }

    @Test
    void acceptsJpegPngAndWebp_byTheirSignature() {
        assertThat(validator.validate(file("image/jpeg", JPEG))).isEqualTo(VisitPhotoFormat.JPEG);
        assertThat(validator.validate(file("image/png", PNG))).isEqualTo(VisitPhotoFormat.PNG);
        assertThat(validator.validate(file("image/webp", WEBP))).isEqualTo(VisitPhotoFormat.WEBP);
    }

    @Test
    void ignoresTheClientContentType_whenTheBytesAreAnImage() {
        // O app pode mandar a parte sem Content-Type ou como octet-stream.
        assertThat(validator.validate(file(null, JPEG))).isEqualTo(VisitPhotoFormat.JPEG);
        assertThat(validator.validate(file("application/octet-stream", PNG))).isEqualTo(VisitPhotoFormat.PNG);
    }

    @Test
    void rejectsHtmlDeclaredAsImage() {
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> validator.validate(file("image/jpeg", html)))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_PHOTO_INVALID_FILE_TYPE);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Test
    void rejectsFormatsTheClientsDoNotSend() {
        byte[] gif = { 'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0 };
        byte[] riffWave = { 'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'A', 'V', 'E' };

        assertThatThrownBy(() -> validator.validate(file("image/gif", gif))).isInstanceOf(VisitBusinessException.class);
        assertThatThrownBy(() -> validator.validate(file("image/webp", riffWave))).isInstanceOf(VisitBusinessException.class);
    }

    @Test
    void rejectsAnEmptyFile() {
        assertThatThrownBy(() -> validator.validate(file("image/jpeg", new byte[0])))
                .isInstanceOfSatisfying(VisitBusinessException.class,
                        e -> assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_PHOTO_INVALID_FILE_TYPE));
    }

    @Test
    void acceptsUpToTenMegabytes_andRejectsAbove_with413() {
        byte[] atLimit = new byte[10 * 1024 * 1024];
        System.arraycopy(JPEG, 0, atLimit, 0, JPEG.length);
        byte[] aboveLimit = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, aboveLimit, 0, JPEG.length);

        assertThat(validator.validate(file("image/jpeg", atLimit))).isEqualTo(VisitPhotoFormat.JPEG);
        assertThatThrownBy(() -> validator.validate(file("image/jpeg", aboveLimit)))
                .isInstanceOfSatisfying(VisitBusinessException.class, e -> {
                    assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_PHOTO_TOO_LARGE);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
                });
    }
}
