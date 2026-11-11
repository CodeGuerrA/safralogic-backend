package com.safralogic.backend.modules.sync.domain.port;

import java.time.LocalDateTime;

public interface SyncTombstonePurgePort {

    /**
     * Apaga, numa transação própria, até {@code batchSize} lápides de exclusões feitas antes de {@code cutoff};
     * devolve quantas foram apagadas (menos que {@code batchSize} quer dizer que não sobrou nada vencido).
     */
    int deleteBatchOlderThan(LocalDateTime cutoff, int batchSize);
}
