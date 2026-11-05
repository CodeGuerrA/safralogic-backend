package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para falhas de infraestrutura no Keycloak.
 * Gerencia erros de comunicação e integração (503), grant recusado (401) e senha
 * recusada pela política do Keycloak (400). O 401 fica só para credencial/sessão
 * inválida: os apps leem 401 como "sessão expirada" ou "senha não confere".
 */
@Getter
public class KeycloakException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final KeycloakErrorCode keycloakErrorCode;
    private final String identifier;

    /**
     * Resolve o status HTTP com base no código de erro do Keycloak.
     */
    private static HttpStatus resolveStatus(KeycloakErrorCode errorCode) {
        return switch (errorCode) {
            case KEYCLOAK_INVALID_GRANT -> HttpStatus.UNAUTHORIZED;
            case KEYCLOAK_PASSWORD_REJECTED -> HttpStatus.BAD_REQUEST;
            case KEYCLOAK_USER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case KEYCLOAK_CONNECTIVITY_ERROR, KEYCLOAK_INTEGRATION_ERROR, KEYCLOAK_ROLLBACK_FAILED,
                    KEYCLOAK_PASSWORD_UPDATE_FAILED ->
                HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para erros conhecidos de infraestrutura Keycloak.
     */
    public KeycloakException(KeycloakErrorCode errorCode, String message, String identifier) {
        super(errorCode.getErrorCode(), message, resolveStatus(errorCode));
        this.keycloakErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }

    /**
     * Construtor para erros encapsulados com causa raiz.
     */
    public KeycloakException(KeycloakErrorCode errorCode, String message, String identifier, Throwable cause) {
        super(errorCode.getErrorCode(), message, cause, resolveStatus(errorCode));
        this.keycloakErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }

    /**
     * Construtor genérico para erros técnicos não mapeados.
     */
    public KeycloakException(String message, String identifier, Throwable cause) {
        this(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR, message, identifier, cause);
    }
}
