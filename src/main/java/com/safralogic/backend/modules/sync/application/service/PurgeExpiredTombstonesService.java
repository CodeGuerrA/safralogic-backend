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

    private final SyncTombstonePurgePort purgePort;
    private final Clock clock;

    public int purge() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(SyncChangesService.TOMBSTONE_RETENTION);
        int deleted = purgePort.deleteOlderThan(cutoff);
        log.info("context=PurgeExpiredTombstonesService, action=purge, deleted={}, cutoff={}", deleted, cutoff);
        return deleted;
    }
}
