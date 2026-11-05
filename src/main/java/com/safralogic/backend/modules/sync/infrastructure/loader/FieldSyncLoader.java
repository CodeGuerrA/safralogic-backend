package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.api.mapper.FieldApiMapper;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class FieldSyncLoader implements SyncItemLoader {

    private final FieldRepository repository;
    private final FieldPersistenceMapper persistenceMapper;
    private final FieldApiMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.FIELD;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), FieldJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
