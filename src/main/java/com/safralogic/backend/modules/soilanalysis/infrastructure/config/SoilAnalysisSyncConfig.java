package com.safralogic.backend.modules.soilanalysis.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapper;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapper;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class SoilAnalysisSyncConfig {

    @Bean
    SyncItemLoader soilAnalysisLayerSyncLoader(SoilAnalysisLayerRepository repository, SoilAnalysisLayerPersistenceMapper persistenceMapper, SoilAnalysisApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.SOIL_ANALYSIS_LAYER, repository::findAllById, SoilAnalysisLayerJpaEntity::getId,
                row -> apiMapper.toLayerResponse(persistenceMapper.toDomainEntity(row)));
    }

    @Bean
    SyncItemLoader soilAnalysisSyncLoader(SoilAnalysisRepository repository, SoilAnalysisPersistenceMapper persistenceMapper, SoilAnalysisApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.SOIL_ANALYSIS, repository::findAllById, SoilAnalysisJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
