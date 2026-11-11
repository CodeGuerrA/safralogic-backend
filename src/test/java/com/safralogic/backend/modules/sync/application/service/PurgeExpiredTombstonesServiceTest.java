package com.safralogic.backend.modules.sync.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
        when(purgePort.deleteBatchOlderThan(any(), anyInt())).thenReturn(7);

        int deleted = service.purge();

        LocalDateTime now = LocalDateTime.now(CLOCK);
        verify(purgePort).deleteBatchOlderThan(now.minus(SyncChangesService.TOMBSTONE_RETENTION),
                PurgeExpiredTombstonesService.BATCH_SIZE);
        assertThat(deleted).isEqualTo(7);
    }

    @Test
    void keepsPurgingBatchByBatch_untilABatchComesBackShort() {
        int full = PurgeExpiredTombstonesService.BATCH_SIZE;
        when(purgePort.deleteBatchOlderThan(any(), eq(full))).thenReturn(full, full, 120);

        int deleted = service.purge();

        verify(purgePort, times(3)).deleteBatchOlderThan(any(), eq(full));
        assertThat(deleted).isEqualTo(2 * full + 120);
    }

    @Test
    void anExactMultipleOfTheBatchSize_endsWithOneEmptyBatch() {
        int full = PurgeExpiredTombstonesService.BATCH_SIZE;
        when(purgePort.deleteBatchOlderThan(any(), eq(full))).thenReturn(full, 0);

        assertThat(service.purge()).isEqualTo(full);
        verify(purgePort, times(2)).deleteBatchOlderThan(any(), eq(full));
    }

    @Test
    void theSameCutoffIsUsedInEveryBatchOfARun() {
        int full = PurgeExpiredTombstonesService.BATCH_SIZE;
        when(purgePort.deleteBatchOlderThan(any(), eq(full))).thenReturn(full, full, 0);

        service.purge();

        ArgumentCaptor<LocalDateTime> cutoffs = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(purgePort, times(3)).deleteBatchOlderThan(cutoffs.capture(), eq(full));
        assertThat(cutoffs.getAllValues()).containsOnly(LocalDateTime.now(CLOCK).minus(SyncChangesService.TOMBSTONE_RETENTION));
    }

    @Test
    void aRunNeverExceedsTheBatchCeiling_theRestWaitsForTheNextRun() {
        int full = PurgeExpiredTombstonesService.BATCH_SIZE;
        when(purgePort.deleteBatchOlderThan(any(), eq(full))).thenReturn(full);

        int deleted = service.purge();

        int ceiling = PurgeExpiredTombstonesService.MAX_BATCHES_PER_RUN;
        verify(purgePort, times(ceiling)).deleteBatchOlderThan(any(), eq(full));
        assertThat(deleted).isEqualTo(ceiling * full);
    }

    @Test
    void aFailingBatchPropagates_theBatchesBeforeItStayCommitted() {
        int full = PurgeExpiredTombstonesService.BATCH_SIZE;
        when(purgePort.deleteBatchOlderThan(any(), eq(full))).thenReturn(full)
                .thenThrow(new IllegalStateException("banco fora"));

        assertThatThrownBy(service::purge).isInstanceOf(IllegalStateException.class);
        verify(purgePort, times(2)).deleteBatchOlderThan(any(), eq(full));
    }

    @Test
    void retentionIsTheDeclared180Days() {
        assertThat(SyncChangesService.TOMBSTONE_RETENTION.toDays()).isEqualTo(180);
    }
}
