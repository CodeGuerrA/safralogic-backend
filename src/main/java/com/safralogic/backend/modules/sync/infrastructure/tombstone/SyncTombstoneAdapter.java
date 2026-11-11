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

    /**
     * Um lote por chamada, e cada chamada é uma transação: a trava das linhas e o trabalho de WAL e vacuum
     * ficam em fatias pequenas, em vez de um DELETE único sobre o acúmulo inteiro. Mesma ideia do script
     * docs/sql/2026-11-sync-tombstones-purge.sql. O ORDER BY dá a mesma ordem de trava a quem purgar ao
     * mesmo tempo (duas instâncias), o que evita deadlock; o índice em deleted_at atende o filtro.
     */
    @Override
    @Transactional
    public int deleteBatchOlderThan(LocalDateTime cutoff, int batchSize) {
        return entityManager.createNativeQuery("""
                DELETE FROM sync_tombstones
                 WHERE id IN (SELECT id FROM sync_tombstones
                               WHERE deleted_at < :cutoff
                               ORDER BY deleted_at, id
                               LIMIT :batchSize)""")
                .setParameter("cutoff", cutoff)
                .setParameter("batchSize", batchSize)
                .executeUpdate();
    }
}
