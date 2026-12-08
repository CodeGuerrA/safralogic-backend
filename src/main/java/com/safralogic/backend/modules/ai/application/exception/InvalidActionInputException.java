package com.safralogic.backend.modules.ai.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.ai.domain.enums.RequiredInput;
import com.safralogic.backend.shared.exception.BusinessException;

/**
 * O que a pessoa digitou no cartão não serve (faltou ou é inválido): 400, e a ação continua esperando o clique para
 * ela corrigir e confirmar de novo. A mensagem nunca leva o valor digitado.
 */
public class InvalidActionInputException extends BusinessException {

    public static final String DOCUMENT_ERROR_CODE = "ai.action.invalid-document";

    /** Código estável para o cartão marcar o campo sem ler o texto. */
    public static final String DOCUMENT_PUBLIC_CODE = "INVALID_DOCUMENT";

    public static final String DOCUMENT_MESSAGE = "Informe um CPF ou CNPJ válido.";

    private final RequiredInput required;

    public InvalidActionInputException(RequiredInput required) {
        super(errorCodeOf(required), messageOf(required), HttpStatus.BAD_REQUEST);
        this.required = required;
    }

    @Override
    public String getPublicCode() {
        return switch (required) {
            case DOCUMENT -> DOCUMENT_PUBLIC_CODE;
        };
    }

    private static String errorCodeOf(RequiredInput required) {
        return switch (required) {
            case DOCUMENT -> DOCUMENT_ERROR_CODE;
        };
    }

    private static String messageOf(RequiredInput required) {
        return switch (required) {
            case DOCUMENT -> DOCUMENT_MESSAGE;
        };
    }
}
