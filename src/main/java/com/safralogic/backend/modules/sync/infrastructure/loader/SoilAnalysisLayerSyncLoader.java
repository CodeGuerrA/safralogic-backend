package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapper;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class SoilAnalysisLayerSyncLoader implements SyncItemLoader {

    private final SoilAnalysisLayerRepository repository;
    private final SoilAnalysisLayerPersistenceMapper persistenceMapper;
    private final SoilAnalysisApiMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.SOIL_ANALYSIS_LAYER;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), SoilAnalysisLayerJpaEntity::getId,
                row -> apiMapper.toLayerResponse(persistenceMapper.toDomainEntity(row)));
    }
}
