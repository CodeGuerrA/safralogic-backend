package com.safralogic.backend.modules.agrilibrary.domain.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;

public class AgriLibraryNotFoundException extends AgriLibraryException {

    public AgriLibraryNotFoundException(Long id) {
        super(
                AgriLibraryErrorCode.AGRI_LIBRARY_NOT_FOUND.getMessageKey(),
                "Agricultural library item not found.",
                HttpStatus.NOT_FOUND);
        addMetadata("id", id);
    }
}
