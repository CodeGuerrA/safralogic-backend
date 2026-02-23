package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import org.springframework.http.HttpStatus;

/**
 * Excecao lancada quando ocorre falha no processamento de template de email.
 *
 * <p>Retorna HTTP 500 (Internal Server Error) indicando erro interno
 * ao renderizar o template Thymeleaf. Normalmente causada por template
 * ausente, variavel faltando ou erro de sintaxe no HTML.</p>
 *
 * <p>Construtores seguem o padrao: (message), (message, recipientEmail),
 * (message, recipientEmail, cause).</p>
 *
 * @see EmailTemplateProcessor
 * @see EmailErrorCode#EMAIL_TEMPLATE_ERROR
 */
public class EmailTemplateException extends EmailException {

    /**
     * @param message descricao do erro no template
     */
    public EmailTemplateException(String message) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR, null);
    }

    /**
     * @param message        descricao do erro no template
     * @param recipientEmail email do destinatario
     */
    public EmailTemplateException(String message, String recipientEmail) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                recipientEmail);
    }

    /**
     * @param message        descricao do erro no template
     * @param recipientEmail email do destinatario
     * @param cause          excecao original (ex: TemplateProcessingException)
     */
    public EmailTemplateException(String message, String recipientEmail, Throwable cause) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR,
                recipientEmail, cause);
    }
}
