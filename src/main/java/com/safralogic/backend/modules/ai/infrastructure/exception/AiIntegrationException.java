package com.safralogic.backend.modules.ai.infrastructure.exception;

import org.springframework.http.HttpStatus;

public class AiIntegrationException extends AiException {

    public AiIntegrationException(String message) {
        super(AiErrorCode.INTEGRATION_ERROR.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE);
    }

    public AiIntegrationException(String message, Throwable cause) {
        super(AiErrorCode.INTEGRATION_ERROR.getErrorCode(), message, HttpStatus.SERVICE_UNAVAILABLE, cause);
    }
}
