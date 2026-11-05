package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.api.mapper.AgriculturalLibraryMapper;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class LibrarySyncLoader implements SyncItemLoader {

    private final AgriculturalLibraryRepository repository;
    private final AgriculturalLibraryPersistenceMapper persistenceMapper;
    private final AgriculturalLibraryMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.LIBRARY;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), AgriculturalLibraryJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
