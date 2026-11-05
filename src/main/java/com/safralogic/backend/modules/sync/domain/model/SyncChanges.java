package com.safralogic.backend.modules.sync.domain.model;

import java.util.List;
import java.util.Map;

/**
 * Resultado de uma página do feed, já com o cursor da próxima chamada. {@code etags} traz o ETag de cada item
 * versionado (id para ETag); item sem versão observável fica de fora.
 */
public record SyncChanges(List<Object> items, Map<Long, String> etags, List<Long> deletedIds, String nextCursor,
        boolean hasMore) {
}
