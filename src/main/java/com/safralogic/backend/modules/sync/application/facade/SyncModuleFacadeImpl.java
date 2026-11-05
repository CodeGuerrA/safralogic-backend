package com.safralogic.backend.modules.sync.application.facade;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.sync.application.service.SyncChangesService;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SyncModuleFacadeImpl implements SyncModuleFacade {

    private final SyncChangesService changesService;

    @Override
    public SyncChanges changes(SyncEntity entity, String ownerId, String cursor, Integer limit) {
        return changesService.changes(entity, ownerId, cursor, limit);
    }
}
