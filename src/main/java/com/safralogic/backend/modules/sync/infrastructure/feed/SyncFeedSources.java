package com.safralogic.backend.modules.sync.infrastructure.feed;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/** Ponto público do pacote: o SQL de lápide reaproveita a mesma regra de posse do feed. */
public final class SyncFeedSources {

    private SyncFeedSources() {
    }

    /**
     * INSERT ... SELECT que grava a lápide das linhas vivas com os ids dados, resolvendo o dono pela
     * própria linha. Parâmetros: entity, deletedAt, ids.
     */
    public static String tombstoneInsertSql(SyncEntity entity) {
        SyncFeedSource source = SyncFeedSource.of(entity);
        return "INSERT INTO sync_tombstones (entity, entity_id, owner_id, deleted_at)"
                + " SELECT CAST(:entity AS VARCHAR(40)), t.id, " + source.ownerColumn()
                + ", CAST(:deletedAt AS TIMESTAMP)"
                + " FROM " + source.from()
                + " WHERE t.id IN (:ids)";
    }
}
