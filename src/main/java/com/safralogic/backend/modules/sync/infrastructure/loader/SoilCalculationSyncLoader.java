package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilCalculationResponse;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class SoilCalculationSyncLoader implements SyncItemLoader {

    private final SoilCalculationRepository repository;
    private final SoilCalculationPersistenceMapper persistenceMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.SOIL_CALCULATION;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), SoilCalculationJpaEntity::getId,
                row -> SoilCalculationResponse.from(persistenceMapper.toDomainEntity(row)));
    }
}
