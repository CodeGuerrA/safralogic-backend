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
public class InvalidRecoveryCodeException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public InvalidRecoveryCodeException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public InvalidRecoveryCodeException(String message, String email, Throwable cause) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.RECOVERY_CODE_INVALID;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
