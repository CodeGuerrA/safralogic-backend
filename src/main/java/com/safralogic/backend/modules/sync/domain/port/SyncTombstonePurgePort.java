package com.safralogic.backend.modules.sync.domain.port;

import java.time.LocalDateTime;

public interface SyncTombstonePurgePort {

    /** Apaga as lápides de exclusões feitas antes de {@code cutoff}; devolve quantas foram apagadas. */
    int deleteOlderThan(LocalDateTime cutoff);
}
