package com.safralogic.backend.modules.sync.infrastructure.tombstone;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncTombstonePort;
import com.safralogic.backend.modules.sync.domain.port.SyncTombstonePurgePort;
import com.safralogic.backend.modules.sync.infrastructure.feed.SyncFeedSource;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Component
class SyncTombstoneAdapter implements SyncTombstonePort, SyncTombstonePurgePort {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void recordDeleted(SyncEntity entity, Collection<Long> ids, LocalDateTime deletedAt) {
        // O dono sai da própria linha (mesma junção do feed), não de um parâmetro que o chamador mande.
        entityManager.createNativeQuery(SyncFeedSource.of(entity).tombstoneInsertSql())
                .setParameter("entity", entity.getPath())
                .setParameter("deletedAt", deletedAt)
                .setParameter("ids", ids)
                .executeUpdate();
    }

    @Override
    @Transactional
    public int deleteOlderThan(LocalDateTime cutoff) {
        return entityManager.createQuery("delete from SyncTombstoneJpaEntity t where t.deletedAt < :cutoff")
                .setParameter("cutoff", cutoff)
                .executeUpdate();
    }
}
