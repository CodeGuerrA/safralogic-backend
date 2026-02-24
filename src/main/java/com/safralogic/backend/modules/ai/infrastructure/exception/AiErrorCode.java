package com.safralogic.backend.modules.ai.infrastructure.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AiErrorCode {

    INTEGRATION_ERROR("ai.integration.error");

    private final String errorCode;
}
