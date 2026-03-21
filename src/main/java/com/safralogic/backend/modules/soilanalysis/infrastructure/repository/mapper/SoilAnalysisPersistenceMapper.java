package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;

@Mapper(componentModel = "spring")
public interface SoilAnalysisPersistenceMapper {

    SoilAnalysisJpaEntity toJpaEntity(SoilAnalysis soilAnalysis);

    SoilAnalysis toDomainEntity(SoilAnalysisJpaEntity jpaEntity);
}
