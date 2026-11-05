package com.safralogic.backend.modules.sync.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncTombstonePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SyncDeletionService implements SyncDeletionRecorder {

    private final SyncTombstonePort tombstonePort;
    private final Clock clock;

    // MANDATORY: a lápide só vale na transação da exclusão; sem ela, uma falha deixaria lápide de linha viva.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDeleted(SyncEntity entity, Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        tombstonePort.recordDeleted(entity, ids, LocalDateTime.now(clock));
        log.debug("context=SyncDeletionService, action=recordDeleted, entity={}, count={}", entity, ids.size());
    }
}
