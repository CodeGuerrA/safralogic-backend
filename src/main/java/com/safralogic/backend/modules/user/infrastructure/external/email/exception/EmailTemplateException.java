package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;
import lombok.Getter;

@Getter
/**
 * Exceção padronizada para o módulo.
 * Implementa a regra de 2 construtores para separação de responsabilidades entre camadas.
 */
public class EmailTemplateException extends BusinessException {

    private static final String METADATA_RECIPIENT = "recipient";
    private final EmailErrorCode emailErrorCode;
    private final String recipient;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public EmailTemplateException(EmailErrorCode errorCode, String message, String recipient) {
        super(errorCode.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.emailErrorCode = errorCode;
        this.recipient = recipient;
        if (recipient != null) addMetadata(METADATA_RECIPIENT, recipient);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public EmailTemplateException(String message, String recipient, Throwable cause) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.emailErrorCode = EmailErrorCode.EMAIL_TEMPLATE_ERROR;
        this.recipient = recipient;
        if (recipient != null) addMetadata(METADATA_RECIPIENT, recipient);
    }
}
