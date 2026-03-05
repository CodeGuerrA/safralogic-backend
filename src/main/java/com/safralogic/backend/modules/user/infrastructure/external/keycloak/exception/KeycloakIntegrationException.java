package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;
import lombok.Getter;

@Getter
/**
 * Exceção padronizada para o módulo.
 * Implementa a regra de 2 construtores para separação de responsabilidades entre camadas.
 */
public class KeycloakIntegrationException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final KeycloakErrorCode keycloakErrorCode;
    private final String identifier;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public KeycloakIntegrationException(KeycloakErrorCode errorCode, String message, String identifier) {
        super(errorCode.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.keycloakErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null) addMetadata(METADATA_IDENTIFIER, identifier);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public KeycloakIntegrationException(String message, String identifier, Throwable cause) {
        super(KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.keycloakErrorCode = KeycloakErrorCode.KEYCLOAK_INTEGRATION_ERROR;
        this.identifier = identifier;
        if (identifier != null) addMetadata(METADATA_IDENTIFIER, identifier);
    }
}
