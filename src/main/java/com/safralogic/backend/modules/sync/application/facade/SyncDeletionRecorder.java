package com.safralogic.backend.modules.sync.application.facade;

import java.util.Collection;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/**
 * Porta de entrada para os módulos que apagam de verdade (sem coluna active): avisam o feed ANTES de
 * excluir, na mesma transação, para o app saber que o id sumiu. O dono é resolvido pela linha ainda viva.
 */
public interface SyncDeletionRecorder {

    void recordDeleted(SyncEntity entity, Collection<Long> ids);
}
