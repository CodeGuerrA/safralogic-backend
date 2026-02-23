package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import org.springframework.http.HttpStatus;

/**
 * Excecao lancada quando ocorre falha no envio de email via SMTP.
 *
 * <p>Retorna HTTP 503 (Service Unavailable) indicando que o servico de email
 * esta temporariamente indisponivel. Utilizada apos esgotar as tentativas
 * de retry configuradas no {@code EmailSenderService}.</p>
 *
 * <p>Construtores seguem o padrao: (message), (message, recipientEmail),
 * (message, recipientEmail, cause).</p>
 *
 * @see EmailSenderService
 * @see EmailErrorCode#EMAIL_SEND_FAILED
 */
public class EmailSendException extends EmailException {

    /**
     * @param message descricao da falha no envio
     */
    public EmailSendException(String message) {
        super(EmailErrorCode.EMAIL_SEND_FAILED.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE, null);
    }

    /**
     * @param message        descricao da falha no envio
     * @param recipientEmail email do destinatario
     */
    public EmailSendException(String message, String recipientEmail) {
        super(EmailErrorCode.EMAIL_SEND_FAILED.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE, recipientEmail);
    }

    /**
     * @param message        descricao da falha no envio
     * @param recipientEmail email do destinatario
     * @param cause          excecao original (ex: MailException)
     */
    public EmailSendException(String message, String recipientEmail, Throwable cause) {
        super(EmailErrorCode.EMAIL_SEND_FAILED.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE, recipientEmail,
                cause);
    }
}
