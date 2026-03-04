package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Excecao lancada quando ocorre falha no envio de email via SMTP.
 */
public class EmailSendException extends BusinessException {

    public EmailSendException(String message) {
        super(EmailErrorCode.EMAIL_SEND_FAILED.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE);
    }

    public EmailSendException(String message, String recipientEmail) {
        super(EmailErrorCode.EMAIL_SEND_FAILED.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE);
        if (recipientEmail != null) {
            addMetadata("recipientEmail", recipientEmail);
        }
    }

    public EmailSendException(String message, String recipientEmail, Throwable cause) {
        super(EmailErrorCode.EMAIL_SEND_FAILED.getErrorCode(), message, cause, HttpStatus.SERVICE_UNAVAILABLE);
        if (recipientEmail != null) {
            addMetadata("recipientEmail", recipientEmail);
        }
    }
}
