package com.safralogic.backend.modules.sync.application.facade;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;

/** Leitura do feed de mudanças, para a camada web. */
public interface SyncModuleFacade {

    SyncChanges changes(SyncEntity entity, String ownerId, String cursor, Integer limit);
}
