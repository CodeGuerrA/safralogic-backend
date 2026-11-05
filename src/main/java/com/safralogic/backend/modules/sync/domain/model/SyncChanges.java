package com.safralogic.backend.modules.sync.domain.model;

import java.util.List;

/** Resultado de uma página do feed, já com o cursor da próxima chamada. */
public record SyncChanges(List<Object> items, List<Long> deletedIds, String nextCursor, boolean hasMore) {
}
