package com.safralogic.backend.modules.sync.infrastructure.tombstone;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncTombstonePort;
import com.safralogic.backend.modules.sync.infrastructure.feed.SyncFeedSources;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Component
class SyncTombstoneAdapter implements SyncTombstonePort {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void recordDeleted(SyncEntity entity, Collection<Long> ids, LocalDateTime deletedAt) {
        // O dono sai da própria linha (mesma junção do feed), não de um parâmetro que o chamador mande.
        entityManager.createNativeQuery(SyncFeedSources.tombstoneInsertSql(entity))
                .setParameter("entity", entity.getPath())
                .setParameter("deletedAt", deletedAt)
                .setParameter("ids", ids)
                .executeUpdate();
    }
}
