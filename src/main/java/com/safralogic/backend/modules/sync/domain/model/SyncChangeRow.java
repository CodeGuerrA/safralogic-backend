package com.safralogic.backend.modules.sync.domain.model;

import java.time.LocalDateTime;

/** Uma linha do feed: o que mudou, quando, e se foi uma exclusão (lógica ou definitiva). */
public record SyncChangeRow(long id, LocalDateTime changedAt, boolean deleted) {

    public SyncPosition position() {
        return new SyncPosition(changedAt, id);
    }
}
