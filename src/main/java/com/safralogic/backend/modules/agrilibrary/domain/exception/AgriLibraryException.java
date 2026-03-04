package com.safralogic.backend.modules.agrilibrary.domain.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * BASE EXCEPTION: Para o módulo AgriLibrary, permitindo campos contextuais no
 * futuro.
 */
public abstract class AgriLibraryException extends BusinessException {

    protected AgriLibraryException(String messageKey, String defaultMessage, HttpStatus status) {
        super(messageKey, defaultMessage, status);
    }

    protected AgriLibraryException(String messageKey, String defaultMessage, Throwable cause, HttpStatus status) {
        super(messageKey, defaultMessage, cause, status);
    }
}
