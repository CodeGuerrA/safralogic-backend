package com.safralogic.backend.modules.sync.application.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.sync.domain.port.SyncTombstonePurgePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Apaga as lápides mais velhas que a retenção. A mesma constante que faz o feed recusar cursor antigo com
 * 410 (SyncChangesService.TOMBSTONE_RETENTION) define o corte: lápide só some depois que nenhum cursor
 * aceito pode mais precisar dela, e quem ficou além disso refaz a carga inteira.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurgeExpiredTombstonesService {

    /** Mesmo tamanho do script manual docs/sql/2026-11-sync-tombstones-purge.sql. */
    static final int BATCH_SIZE = 5_000;

    /** Teto por execução (1 milhão de linhas): o que sobrar é apagado na rotina seguinte. */
    static final int MAX_BATCHES_PER_RUN = 200;

    private final SyncTombstonePurgePort purgePort;
    private final Clock clock;

    /**
     * Apaga em lotes, cada um na sua transação (a porta cuida disso), até um lote vir incompleto ou o teto de
     * lotes. O corte é calculado uma vez: lápide que vencer durante a execução fica para a próxima.
     */
    public int purge() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(SyncChangesService.TOMBSTONE_RETENTION);
        int total = 0;
        int batches = 0;
        int deletedInBatch;
        do {
            deletedInBatch = purgePort.deleteBatchOlderThan(cutoff, BATCH_SIZE);
            total += deletedInBatch;
            batches++;
        } while (deletedInBatch == BATCH_SIZE && batches < MAX_BATCHES_PER_RUN);

        if (deletedInBatch == BATCH_SIZE) {
            log.warn("context=PurgeExpiredTombstonesService, action=purge, result=ceilingReached, batches={}, deleted={}, cutoff={}",
                    batches, total, cutoff);
        } else {
            log.info("context=PurgeExpiredTombstonesService, action=purge, batches={}, deleted={}, cutoff={}",
                    batches, total, cutoff);
        }
        return total;
    }
}
