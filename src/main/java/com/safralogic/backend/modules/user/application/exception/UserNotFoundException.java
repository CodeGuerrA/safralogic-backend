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
public class UserNotFoundException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final UserErrorCode userErrorCode;
    private final String identifier;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public UserNotFoundException(UserErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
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
    public UserNotFoundException(String message, String identifier, Throwable cause) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.identifier = identifier;
        if (identifier != null) addMetadata(METADATA_IDENTIFIER, identifier);
    }
}
