package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Excecao lancada quando ocorre falha no processamento de template de email.
 */
public class EmailTemplateException extends BusinessException {

    public EmailTemplateException(String message) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public EmailTemplateException(String message, String recipientEmail) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        if (recipientEmail != null) {
            addMetadata("recipientEmail", recipientEmail);
        }
    }

    public EmailTemplateException(String message, String recipientEmail, Throwable cause) {
        super(EmailErrorCode.EMAIL_TEMPLATE_ERROR.getErrorCode(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        if (recipientEmail != null) {
            addMetadata("recipientEmail", recipientEmail);
        }
    }
}
