package com.safralogic.backend.modules.agrilibrary.application.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção de domínio para erros de persistência do módulo AgriLibrary.
 */
public class AgriLibraryPersistenceException extends BusinessException {

    public AgriLibraryPersistenceException(String message, Throwable cause) {
        super(null, message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
