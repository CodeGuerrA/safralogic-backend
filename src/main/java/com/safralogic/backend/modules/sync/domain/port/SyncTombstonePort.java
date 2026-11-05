package com.safralogic.backend.modules.sync.domain.port;

import java.time.LocalDateTime;
import java.util.Collection;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

public interface SyncTombstonePort {

    /**
     * Grava a lápide das linhas que ainda existem, com o dono resolvido pela própria linha. Tem de rodar
     * ANTES da exclusão e na mesma transação dela.
     */
    void recordDeleted(SyncEntity entity, Collection<Long> ids, LocalDateTime deletedAt);
}
