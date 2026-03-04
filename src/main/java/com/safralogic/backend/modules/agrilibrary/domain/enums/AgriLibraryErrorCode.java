package com.safralogic.backend.modules.agrilibrary.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * ENUM: Error codes específicos para o módulo AgriLibrary.
 */
@Getter
@RequiredArgsConstructor
public enum AgriLibraryErrorCode {

    AGRI_LIBRARY_NOT_FOUND("error.agrilibrary.not_found");

    private final String messageKey;
}
