package com.safralogic.backend.modules.agrilibrary.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.exception.AgriLibraryException;

public class AgriLibraryPersistenceException extends AgriLibraryException {

    public AgriLibraryPersistenceException(String message, Throwable cause) {
        // Usa null para messageKey porque erros de infra normalmente não são
        // mapeados para códigos de usuário final. O ideal seria ter uma Exception
        // genérica de infraestrutura ou mapear como INTERNAL_SERVER_ERROR
        super(null, message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
