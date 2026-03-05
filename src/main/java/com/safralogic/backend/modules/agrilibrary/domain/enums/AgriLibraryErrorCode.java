package com.safralogic.backend.modules.agrilibrary.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * ENUM: Error codes específicos para o módulo AgriLibrary.
 */
@Getter
@RequiredArgsConstructor
public enum AgriLibraryErrorCode {

    AGRI_LIBRARY_NOT_FOUND("error.agrilibrary.not_found"),
    AGRI_LIBRARY_PERSISTENCE_ERROR("error.agrilibrary.persistence");

    private final String messageKey;
}
