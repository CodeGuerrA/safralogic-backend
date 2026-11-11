package com.safralogic.backend.modules.sync.infrastructure.tombstone;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/** A purga apaga só o que é anterior ao corte; a lápide dentro do prazo continua para os cursores aceitos. */
@DataJpaTest
@Import(SyncTombstoneAdapter.class)
class SyncTombstonePurgeAdapterTest {

    private static final LocalDateTime CUTOFF = LocalDateTime.of(2026, 5, 14, 12, 0);

    @Autowired private SyncTombstoneAdapter adapter;
    @Autowired private TestEntityManager entityManager;

    private void tombstone(long entityId, LocalDateTime deletedAt) {
        SyncTombstoneJpaEntity row = new SyncTombstoneJpaEntity();
        row.setEntity("fields");
        row.setEntityId(entityId);
        row.setOwnerId("ana");
        row.setDeletedAt(deletedAt);
        entityManager.persist(row);
    }

    @Test
    void deletesOnlyTheTombstonesOlderThanTheCutoff() {
        tombstone(1L, CUTOFF.minusDays(1));
        tombstone(2L, CUTOFF.minusSeconds(1));
        tombstone(3L, CUTOFF);
        tombstone(4L, CUTOFF.plusDays(30));
        entityManager.flush();

        int deleted = adapter.deleteOlderThan(CUTOFF);
        entityManager.clear();

        assertThat(deleted).isEqualTo(2);
        List<Long> remaining = entityManager.getEntityManager()
                .createQuery("select t.entityId from SyncTombstoneJpaEntity t order by t.entityId", Long.class)
                .getResultList();
        assertThat(remaining).containsExactly(3L, 4L);
    }
}
