package com.safralogic.backend.modules.sync.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.sync.domain.port.SyncTombstonePurgePort;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * O corte da purga é o mesmo prazo que faz o feed devolver 410: a lápide só some depois que nenhum cursor
 * aceito pode mais precisar dela.
 */
class PurgeExpiredTombstonesServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"), BrazilDateTime.ZONE);

    private final SyncTombstonePurgePort purgePort = mock(SyncTombstonePurgePort.class);
    private final PurgeExpiredTombstonesService service = new PurgeExpiredTombstonesService(purgePort, CLOCK);

    @Test
    void cutoffIsNowMinusTheRetentionUsedByTheCursorRule() {
        when(purgePort.deleteOlderThan(org.mockito.ArgumentMatchers.any())).thenReturn(7);

        int deleted = service.purge();

        LocalDateTime now = LocalDateTime.now(CLOCK);
        verify(purgePort).deleteOlderThan(now.minus(SyncChangesService.TOMBSTONE_RETENTION));
        assertThat(deleted).isEqualTo(7);
    }

    @Test
    void retentionIsTheDeclared180Days() {
        assertThat(SyncChangesService.TOMBSTONE_RETENTION.toDays()).isEqualTo(180);
    }
}
