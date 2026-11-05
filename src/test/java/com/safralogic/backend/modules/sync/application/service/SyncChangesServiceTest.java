package com.safralogic.backend.modules.sync.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChangeRow;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;
import com.safralogic.backend.modules.sync.domain.model.SyncCursor;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;
import com.safralogic.backend.modules.sync.domain.port.SyncChangeFeedPort;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.Versioned;
import com.safralogic.backend.shared.util.BrazilDateTime;

/** Regras do cursor e da janela, sem banco: o feed é um fake em memória, o relógio é fixo. */
class SyncChangesServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 5, 12, 0);
    private final Clock clock = Clock.fixed(NOW.atZone(BrazilDateTime.ZONE).toInstant(), BrazilDateTime.ZONE);
    private final SyncCursorCodec codec = new SyncCursorCodec();
    private final List<SyncChangeRow> rows = new ArrayList<>();

    private final SyncChangeFeedPort feed = (entity, owner, after, limit) -> rows.stream()
            .filter(r -> r.position().changedAt().isAfter(after.changedAt())
                    || (r.changedAt().equals(after.changedAt()) && r.id() > after.id()))
            .sorted(Comparator.comparing(SyncChangeRow::changedAt).thenComparingLong(SyncChangeRow::id))
            .limit(limit).toList();

    private SyncChangesService service() {
        List<SyncItemLoader> loaders = Arrays.stream(SyncEntity.values()).map(e -> (SyncItemLoader) new SyncItemLoader() {
            @Override
            public SyncEntity entity() {
                return e;
            }

            @Override
            public Map<Long, Object> load(Collection<Long> ids) {
                Map<Long, Object> out = new LinkedHashMap<>();
                ids.forEach(id -> out.put(id, "item-" + id));
                return out;
            }
        }).toList();
        return new SyncChangesService(feed, codec, clock, loaders);
    }

    private void row(long id, LocalDateTime at, boolean deleted) {
        rows.add(new SyncChangeRow(id, at, deleted));
    }

    @Test
    void splitsLiveItemsFromDeletedIdsAndKeepsTheFeedOrder() {
        row(1, NOW.minusDays(3), false);
        row(2, NOW.minusDays(2), true);
        row(3, NOW.minusDays(1), false);

        SyncChanges page = service().changes(SyncEntity.OPERATION, "ana", null, null);

        assertThat(page.items()).containsExactly("item-1", "item-3");
        assertThat(page.deletedIds()).containsExactly(2L);
        assertThat(page.hasMore()).isFalse();
    }

    @Test
    void anOldCursorAdvancesToTheLastRowExactly() {
        row(1, NOW.minusDays(3), false);

        SyncChanges page = service().changes(SyncEntity.OPERATION, "ana", null, null);

        assertThat(codec.decode(page.nextCursor(), SyncEntity.OPERATION).position())
                .isEqualTo(new SyncPosition(NOW.minusDays(3), 1));
    }

    @Test
    void recentRowsNeverPushTheCursorPastNowMinusFiveMinutes() {
        row(1, NOW.minusSeconds(20), false);

        SyncChanges page = service().changes(SyncEntity.OPERATION, "ana", null, null);

        assertThat(codec.decode(page.nextCursor(), SyncEntity.OPERATION).position())
                .isEqualTo(new SyncPosition(NOW.minusMinutes(5), 0));
        // e a próxima leitura devolve a linha de novo (o app aplica por upsert)
        SyncChanges again = service().changes(SyncEntity.OPERATION, "ana", page.nextCursor(), null);
        assertThat(again.items()).containsExactly("item-1");
    }

    @Test
    void theCursorNeverMovesBackwards() {
        SyncCursor ahead = new SyncCursor(new SyncPosition(NOW.minusMinutes(1), 9), NOW.minusMinutes(1));
        String cursor = codec.encode(SyncEntity.OPERATION, ahead);

        SyncChanges page = service().changes(SyncEntity.OPERATION, "ana", cursor, null);

        assertThat(codec.decode(page.nextCursor(), SyncEntity.OPERATION).position()).isEqualTo(ahead.position());
    }

    @Test
    void pagesAreCutAtTheLimitAndHasMoreIsTrueUntilTheLast() {
        for (long i = 1; i <= 5; i++) {
            row(i, NOW.minusDays(10).plusMinutes(i), false);
        }

        SyncChanges first = service().changes(SyncEntity.OPERATION, "ana", null, 2);
        SyncChanges second = service().changes(SyncEntity.OPERATION, "ana", first.nextCursor(), 2);
        SyncChanges third = service().changes(SyncEntity.OPERATION, "ana", second.nextCursor(), 2);

        assertThat(first.items()).containsExactly("item-1", "item-2");
        assertThat(first.hasMore()).isTrue();
        assertThat(second.items()).containsExactly("item-3", "item-4");
        assertThat(third.items()).containsExactly("item-5");
        assertThat(third.hasMore()).isFalse();
    }

    @Test
    void limitHasACeilingAndAFloor() {
        for (long i = 1; i <= SyncChangesService.MAX_LIMIT + 10; i++) {
            row(i, NOW.minusDays(10).plusSeconds(i), false);
        }

        SyncChanges page = service().changes(SyncEntity.OPERATION, "ana", null, 1_000_000);

        assertThat(page.items()).hasSize(SyncChangesService.MAX_LIMIT);
        assertThat(page.hasMore()).isTrue();
        assertThatThrownBy(() -> service().changes(SyncEntity.OPERATION, "ana", null, 0))
                .isInstanceOfSatisfying(SyncBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void expiryCountsFromTheIssueTimeNotFromTheRowDate() {
        String freshOnOldData = codec.encode(SyncEntity.OPERATION,
                new SyncCursor(new SyncPosition(NOW.minusDays(400), 1), NOW.minusDays(179)));
        String stale = codec.encode(SyncEntity.OPERATION,
                new SyncCursor(new SyncPosition(NOW.minusDays(1), 1), NOW.minusDays(181)));

        assertThat(service().changes(SyncEntity.OPERATION, "ana", freshOnOldData, null)).isNotNull();
        assertThatThrownBy(() -> service().changes(SyncEntity.OPERATION, "ana", stale, null))
                .isInstanceOfSatisfying(SyncBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.GONE));
    }

    @Test
    void anIdThatVanishedBetweenFeedAndLoadIsSimplyAbsent() {
        row(1, NOW.minusDays(1), false);
        SyncChangesService withEmptyLoader = new SyncChangesService(feed, codec, clock,
                Arrays.stream(SyncEntity.values()).map(e -> (SyncItemLoader) new SyncItemLoader() {
                    @Override
                    public SyncEntity entity() {
                        return e;
                    }

                    @Override
                    public Map<Long, Object> load(Collection<Long> ids) {
                        return Map.of();
                    }
                }).toList());

        assertThat(withEmptyLoader.changes(SyncEntity.OPERATION, "ana", null, null).items()).isEmpty();
    }

    @Test
    void etagsCoverOnlyVersionedItemsAndMatchTheRouteEtag() {
        row(1, NOW.minusDays(2), false);
        row(2, NOW.minusDays(1), false);
        LocalDateTime created = LocalDateTime.of(2026, 11, 1, 8, 0);
        LocalDateTime updated = LocalDateTime.of(2026, 11, 2, 9, 30, 15);
        Versioned versioned = new Versioned() {
            @Override
            public LocalDateTime createdAt() {
                return created;
            }

            @Override
            public LocalDateTime updatedAt() {
                return updated;
            }
        };
        SyncChangesService withVersioned = new SyncChangesService(feed, codec, clock,
                Arrays.stream(SyncEntity.values()).map(e -> (SyncItemLoader) new SyncItemLoader() {
                    @Override
                    public SyncEntity entity() {
                        return e;
                    }

                    @Override
                    public Map<Long, Object> load(Collection<Long> ids) {
                        Map<Long, Object> out = new LinkedHashMap<>();
                        out.put(1L, versioned);
                        out.put(2L, "plain");
                        return out;
                    }
                }).toList());

        SyncChanges page = withVersioned.changes(SyncEntity.OPERATION, "ana", null, null);

        assertThat(page.items()).hasSize(2);
        assertThat(page.etags()).containsOnlyKeys(1L)
                .containsEntry(1L, ETags.of(created, updated).orElseThrow());
    }
}
