package com.safralogic.backend.modules.ai.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

public class AiIntegrationException extends BusinessException {

    public AiIntegrationException(String message) {
        super("AI_INTEGRATION_ERROR", message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    public AiIntegrationException(String message, Throwable cause) {
        super("AI_INTEGRATION_ERROR", message, cause, HttpStatus.BAD_GATEWAY);
    }
}
