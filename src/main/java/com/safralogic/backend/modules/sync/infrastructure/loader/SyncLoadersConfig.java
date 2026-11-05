package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.agrilibrary.api.mapper.AgriculturalLibraryMapper;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilCalculationResponse;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapper;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;
import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapper;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;
import com.safralogic.backend.modules.field.api.mapper.FieldApiMapper;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;
import com.safralogic.backend.modules.producer.api.mapper.ProducerApiMapper;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;
import com.safralogic.backend.modules.reports.api.dto.ReportResponseDTO;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapper;
import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapper;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapper;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;

/**
 * Um loader por entidade sincronizável. Cada um reaproveita o repositório e os mapeadores do módulo dono da
 * tabela, para o item ser byte a byte o DTO que a rota atual devolve. A decisão de posse fica no feed
 * (consulta nativa), não aqui; veja {@link SyncLoader}.
 */
@Configuration
class SyncLoadersConfig {

    @Bean
    SyncItemLoader cycleSyncLoader(CycleRepository repository, CyclePersistenceMapper persistenceMapper, CycleApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.CYCLE, repository::findAllById, CycleJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }

    @Bean
    SyncItemLoader farmSyncLoader(FarmRepository repository, FarmPersistenceMapper persistenceMapper, FarmApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.FARM, repository::findAllById, FarmJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomain(row)));
    }

    @Bean
    SyncItemLoader fieldSyncLoader(FieldRepository repository, FieldPersistenceMapper persistenceMapper, FieldApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.FIELD, repository::findAllById, FieldJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }

    @Bean
    SyncItemLoader librarySyncLoader(AgriculturalLibraryRepository repository, AgriculturalLibraryPersistenceMapper persistenceMapper, AgriculturalLibraryMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.LIBRARY, repository::findAllById, AgriculturalLibraryJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }

    @Bean
    SyncItemLoader operationSyncLoader(OperationRepository repository, OperationPersistenceMapper persistenceMapper, OperationApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.OPERATION, repository::findAllById, OperationJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomain(row)));
    }

    @Bean
    SyncItemLoader producerSyncLoader(ProducerRepository repository, ProducerPersistenceMapper persistenceMapper, ProducerApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.PRODUCER, repository::findAllById, ProducerJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomain(row)));
    }

    @Bean
    SyncItemLoader reportSyncLoader(ReportRepository repository, ReportPersistenceMapper persistenceMapper) {
        return new SyncLoader<>(SyncEntity.REPORT, repository::findAllById, ReportJpaEntity::getId,
                row -> ReportResponseDTO.from(persistenceMapper.toDomainEntity(row)));
    }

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

    @Bean
    SyncItemLoader soilCalculationSyncLoader(SoilCalculationRepository repository, SoilCalculationPersistenceMapper persistenceMapper) {
        return new SyncLoader<>(SyncEntity.SOIL_CALCULATION, repository::findAllById, SoilCalculationJpaEntity::getId,
                row -> SoilCalculationResponse.from(persistenceMapper.toDomainEntity(row)));
    }

    @Bean
    SyncItemLoader visitSyncLoader(VisitRepository repository, VisitPersistenceMapper persistenceMapper, VisitApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.VISIT, ids -> repository.fetchDiagnosticItems(List.copyOf(ids)), VisitJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
