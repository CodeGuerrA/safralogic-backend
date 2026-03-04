package com.safralogic.backend.modules.ai.infrastructure.exception;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Exceção lançada quando ocorre erro na integração com serviços de IA.
 */
public class AiIntegrationException extends BusinessException {

    public AiIntegrationException(String message) {
        super("AI_INTEGRATION_ERROR", message, HttpStatus.SERVICE_UNAVAILABLE);
    }

    public AiIntegrationException(String message, Throwable cause) {
        super("AI_INTEGRATION_ERROR", message, cause, HttpStatus.SERVICE_UNAVAILABLE);
    }
}
