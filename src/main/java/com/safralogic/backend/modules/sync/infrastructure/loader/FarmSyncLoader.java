package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapper;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class FarmSyncLoader implements SyncItemLoader {

    private final FarmRepository repository;
    private final FarmPersistenceMapper persistenceMapper;
    private final FarmApiMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.FARM;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), FarmJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomain(row)));
    }
}
