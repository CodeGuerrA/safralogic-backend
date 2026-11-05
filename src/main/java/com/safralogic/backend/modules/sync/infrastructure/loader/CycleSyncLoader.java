package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class CycleSyncLoader implements SyncItemLoader {

    private final CycleRepository repository;
    private final CyclePersistenceMapper persistenceMapper;
    private final CycleApiMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.CYCLE;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), CycleJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
