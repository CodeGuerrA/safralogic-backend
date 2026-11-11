package com.safralogic.backend.modules.visit.application.validator;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitPhotoFormat;

import lombok.extern.slf4j.Slf4j;

/**
 * Confere a foto da visita: tamanho (teto de negócio de 10 MB, abaixo do limite do servlet) e o
 * formato real pela assinatura dos primeiros bytes. O Content-Type vem do cliente e se falsifica
 * em segundos, então não conta: o app pode até mandar a parte sem tipo.
 */
@Slf4j
@Component
public class VisitPhotoValidator {

    static final long MAX_BYTES = 10L * 1024 * 1024;

    /** @return o formato detectado pela assinatura, que é o que decide a extensão e o tipo guardados. */
    public VisitPhotoFormat validate(byte[] content) {
        if (content.length > MAX_BYTES) {
            log.warn("Foto acima do teto: size={}", content.length);
            throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_TOO_LARGE,
                    "Foto com " + content.length + " bytes passa do teto de 10 MB.");
        }
        return detect(content).orElseThrow(() -> {
            log.warn("Foto com assinatura inválida: size={}", content.length);
            return new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_INVALID_FILE_TYPE,
                    "O arquivo não é uma imagem JPEG, PNG ou WebP.");
        });
    }

    private Optional<VisitPhotoFormat> detect(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return Optional.of(VisitPhotoFormat.JPEG);
        }
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return Optional.of(VisitPhotoFormat.PNG);
        }
        if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return Optional.of(VisitPhotoFormat.WEBP);
        }
        return Optional.empty();
    }
}
