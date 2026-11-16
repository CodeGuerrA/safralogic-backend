package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio do módulo de Usuário.
 * Gerencia erros de validação (400), autenticação (401), permissão (403),
 * conflitos (409) e falhas técnicas (500).
 */
@Getter
public class UserBusinessException extends BusinessException {

    private final UserErrorCode userErrorCode;
    private final String identifier;

    /**
     * Resolve o status HTTP com base no código de erro do usuário.
     *
     * @param errorCode Código de erro específico
     * @return HttpStatus correspondente
     */
    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return switch (errorCode) {
            case EMAIL_ALREADY_EXISTS -> HttpStatus.CONFLICT;
            case AUTHENTICATION_FAILED, TOKEN_REFRESH_FAILED -> HttpStatus.UNAUTHORIZED;
            case MANDATORY_PASSWORD_CHANGE -> HttpStatus.PRECONDITION_REQUIRED;
            case USER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case EMAIL_CHANGE_FLOW_CHANGED -> HttpStatus.GONE;
            case USER_CREATION_FAILED, USER_UPDATE_FAILED, USER_SAVE_FAILED, USER_READ_FAILED,
                    ROLE_ASSIGNMENT_FAILED, LOGOUT_FAILED ->
                HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * Código estável de máquina só para os erros que o cliente precisa distinguir de outros 400
     * (a tela troca a mensagem do campo conforme o código); os demais seguem sem o campo.
     */
    @Override
    public String getPublicCode() {
        return switch (userErrorCode) {
            case EMAIL_CHANGE_WRONG_PASSWORD, EMAIL_CHANGE_TOKEN_INVALID, EMAIL_CHANGE_FLOW_CHANGED,
                    EMAIL_UNCHANGED -> userErrorCode.name();
            default -> null;
        };
    }

    /**
     * Construtor para erros de negócio com identificador (ex: email, username).
     *
     * @param errorCode  Código de erro do enum
     * @param message    Mensagem de log interna
     * @param identifier Identificador relacionado à operação (opcional)
     */
    public UserBusinessException(UserErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.identifier = identifier;
    }

    /**
     * Construtor para erros genéricos ou técnicos com causa raiz.
     *
     * @param errorCode  Código de erro do enum
     * @param message    Mensagem de log interna
     * @param identifier Identificador relacionado à operação (opcional)
     * @param cause      Causa original da exceção
     */
    public UserBusinessException(UserErrorCode errorCode, String message, String identifier, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.identifier = identifier;
    }
}
