package com.safralogic.backend.modules.sync.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChangeRow;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;
import com.safralogic.backend.modules.sync.domain.model.SyncCursor;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;
import com.safralogic.backend.modules.sync.domain.port.SyncChangeFeedPort;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * A janela de 5 minutos quando a leitura tem mais de uma página. O teto vale desde o INÍCIO da leitura:
 * uma linha que confirma atrasada entre uma página e outra fica atrás da posição já lida, e só desce de
 * novo se o cursor final não tiver passado de (início da leitura - 5 min).
 */
class SyncCursorWindowAcrossPagesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 5, 12, 0);

    private LocalDateTime current = NOW;
    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return BrazilDateTime.ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.atZone(BrazilDateTime.ZONE).toInstant();
        }
    };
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

    private void row(long id, LocalDateTime at) {
        rows.add(new SyncChangeRow(id, at, false));
    }

    private SyncChanges read(String cursor, int limit) {
        return service().changes(SyncEntity.OPERATION, "ana", cursor, limit);
    }

    private SyncPosition positionOf(SyncChanges page) {
        return codec.decode(page.nextCursor(), SyncEntity.OPERATION).position();
    }

    @Test
    void theFinalCursorStaysAtTheCeilingOfTheReadStart_whenThePagesEnterTheWindow() {
        row(1, NOW.minusSeconds(60));
        row(2, NOW.minusSeconds(50));
        row(3, NOW.minusSeconds(40));

        SyncChanges first = read(null, 2);
        current = NOW.plusSeconds(10);
        SyncChanges last = read(first.nextCursor(), 2);

        assertThat(first.hasMore()).isTrue();
        assertThat(last.items()).containsExactly("item-3");
        assertThat(last.hasMore()).isFalse();
        assertThat(positionOf(last)).isEqualTo(new SyncPosition(NOW.minusMinutes(5), 0));
    }

    @Test
    void aRowCommittedLateBetweenTwoPagesComesDownOnTheNextRead() {
        row(1, NOW.minusSeconds(60));
        row(2, NOW.minusSeconds(50));
        row(3, NOW.minusSeconds(40));

        SyncChanges first = read(null, 2);
        // A transação lenta confirma agora, com a data de antes: fica atrás da posição que a página 1 já leu.
        row(9, NOW.minusSeconds(55));
        current = NOW.plusSeconds(10);
        SyncChanges last = read(first.nextCursor(), 2);
        current = NOW.plusMinutes(1);
        SyncChanges nextRead = read(last.nextCursor(), 50);

        assertThat(last.items()).doesNotContain("item-9");
        assertThat(nextRead.items()).contains("item-9");
    }

    @Test
    void moreRowsThanTheLimitInsideTheWindowStillReachTheLastPage() {
        for (long i = 1; i <= 5; i++) {
            row(i, NOW.minusSeconds(100 - i));
        }

        List<Object> seen = new ArrayList<>();
        String cursor = null;
        int requests = 0;
        boolean hasMore = true;
        while (hasMore && requests < 10) {
            SyncChanges page = read(cursor, 2);
            seen.addAll(page.items());
            cursor = page.nextCursor();
            hasMore = page.hasMore();
            requests++;
        }

        assertThat(requests).isEqualTo(3);
        assertThat(seen).containsExactly("item-1", "item-2", "item-3", "item-4", "item-5");
    }

    @Test
    void aCursorIssuedBeforeThisRuleAndAheadOfTheCeilingGoesBackAndReadsAgain() {
        // Cursor emitido pela regra antiga: a posição passou de (emissão - 5 min) durante uma paginação.
        String legacy = codec.encode(SyncEntity.OPERATION,
                new SyncCursor(new SyncPosition(NOW.minusMinutes(1), 9), NOW.minusMinutes(1)));
        row(5, NOW.minusMinutes(3));

        SyncChanges page = read(legacy, 50);

        assertThat(page.items()).containsExactly("item-5");
        assertThat(positionOf(page)).isEqualTo(new SyncPosition(NOW.minusMinutes(5), 0));
    }
}
