package com.safralogic.backend.modules.alert.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AlertErrorCode {

    ALERT_NOT_FOUND("alert.not-found"),
    ALERT_READ_FAILED("alert.read-failed"),
    ALERT_SAVE_FAILED("alert.save-failed");

    private final String messageKey;
}
