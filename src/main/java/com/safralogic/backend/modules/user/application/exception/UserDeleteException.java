package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
/**
 * Exceção padronizada para o módulo.
 * Implementa a regra de 2 construtores para separação de responsabilidades entre camadas.
 */
public class UserDeleteException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final UserErrorCode userErrorCode;
    private final String identifier;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return errorCode == UserErrorCode.USER_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public UserDeleteException(UserErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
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
    public UserDeleteException(String message, String identifier, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.identifier = identifier;
        if (identifier != null) addMetadata(METADATA_IDENTIFIER, identifier);
    }
}
