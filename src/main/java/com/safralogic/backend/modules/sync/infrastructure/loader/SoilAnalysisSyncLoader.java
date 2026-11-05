package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapper;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class SoilAnalysisSyncLoader implements SyncItemLoader {

    private final SoilAnalysisRepository repository;
    private final SoilAnalysisPersistenceMapper persistenceMapper;
    private final SoilAnalysisApiMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.SOIL_ANALYSIS;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), SoilAnalysisJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
