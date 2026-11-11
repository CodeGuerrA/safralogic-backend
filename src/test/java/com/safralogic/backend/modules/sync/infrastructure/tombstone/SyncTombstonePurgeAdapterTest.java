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

    private List<Long> remainingIds() {
        entityManager.clear();
        return entityManager.getEntityManager()
                .createQuery("select t.entityId from SyncTombstoneJpaEntity t order by t.entityId", Long.class)
                .getResultList();
    }

    @Test
    void deletesOnlyTheTombstonesOlderThanTheCutoff() {
        tombstone(1L, CUTOFF.minusDays(1));
        tombstone(2L, CUTOFF.minusSeconds(1));
        tombstone(3L, CUTOFF);
        tombstone(4L, CUTOFF.plusDays(30));
        entityManager.flush();

        int deleted = adapter.deleteBatchOlderThan(CUTOFF, 100);

        assertThat(deleted).isEqualTo(2);
        assertThat(remainingIds()).containsExactly(3L, 4L);
    }

    @Test
    void aBatchDeletesNoMoreThanTheBatchSize_theOldestFirst() {
        tombstone(1L, CUTOFF.minusDays(5));
        tombstone(2L, CUTOFF.minusDays(4));
        tombstone(3L, CUTOFF.minusDays(3));
        tombstone(4L, CUTOFF.minusDays(2));
        tombstone(5L, CUTOFF.minusDays(1));
        tombstone(6L, CUTOFF.plusDays(1));
        entityManager.flush();

        int deleted = adapter.deleteBatchOlderThan(CUTOFF, 2);

        assertThat(deleted).isEqualTo(2);
        assertThat(remainingIds()).containsExactly(3L, 4L, 5L, 6L);
    }

    @Test
    void repeatingBatchesDrainsEverythingExpired_andTheLastBatchComesBackShort() {
        for (long id = 1; id <= 7; id++) {
            tombstone(id, CUTOFF.minusHours(id));
        }
        tombstone(8L, CUTOFF.plusHours(1));
        entityManager.flush();

        List<Integer> batches = new java.util.ArrayList<>();
        int deleted;
        do {
            deleted = adapter.deleteBatchOlderThan(CUTOFF, 3);
            batches.add(deleted);
        } while (deleted == 3);

        assertThat(batches).containsExactly(3, 3, 1);
        assertThat(remainingIds()).containsExactly(8L);
    }

    @Test
    void nothingExpired_deletesNothing() {
        tombstone(1L, CUTOFF.plusDays(1));
        entityManager.flush();

        assertThat(adapter.deleteBatchOlderThan(CUTOFF, 5_000)).isZero();
        assertThat(remainingIds()).containsExactly(1L);
    }
}
