package com.safralogic.backend.modules.sync.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SyncErrorCode {

    SYNC_ENTITY_UNKNOWN("sync.entity-unknown"),
    SYNC_CURSOR_INVALID("sync.cursor-invalid"),
    SYNC_CURSOR_EXPIRED("sync.cursor-expired"),
    SYNC_LIMIT_INVALID("sync.limit-invalid");

    private final String messageKey;
}
