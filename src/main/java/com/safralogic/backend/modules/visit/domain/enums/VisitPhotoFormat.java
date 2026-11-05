package com.safralogic.backend.modules.visit.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Formatos de foto aceitos na visita: os que o web (jpeg, png, webp) e o app enviam. */
@Getter
@RequiredArgsConstructor
public enum VisitPhotoFormat {

    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp");

    private final String mimeType;
    private final String extension;
}
