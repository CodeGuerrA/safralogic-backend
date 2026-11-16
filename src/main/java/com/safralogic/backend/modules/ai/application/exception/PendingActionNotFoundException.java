package com.safralogic.backend.modules.ai.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * Ação inexistente, vencida, já usada ou de outra pessoa: a mesma resposta nos quatro casos, para não
 * revelar que o id existe.
 */
public class PendingActionNotFoundException extends BusinessException {

    public static final String ERROR_CODE = "ai.action.not-found";

    public PendingActionNotFoundException() {
        super(ERROR_CODE, "Ação não encontrada", HttpStatus.NOT_FOUND);
    }
}
