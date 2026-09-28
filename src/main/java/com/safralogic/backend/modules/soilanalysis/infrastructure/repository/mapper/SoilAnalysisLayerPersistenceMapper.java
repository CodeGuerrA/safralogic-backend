package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;

@Mapper(componentModel = "spring")
public interface SoilAnalysisLayerPersistenceMapper {

    SoilAnalysisLayer toDomainEntity(SoilAnalysisLayerJpaEntity jpaEntity);

    SoilAnalysisLayerJpaEntity toJpaEntity(SoilAnalysisLayer layer);
}
