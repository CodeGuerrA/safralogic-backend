package com.safralogic.backend.modules.ai.infrastructure.exception;

import lombok.Getter;

@Getter
public enum AiErrorCode {

    INTEGRATION_ERROR("ai.integration.error");

    private final String errorCode;

    AiErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }
}
