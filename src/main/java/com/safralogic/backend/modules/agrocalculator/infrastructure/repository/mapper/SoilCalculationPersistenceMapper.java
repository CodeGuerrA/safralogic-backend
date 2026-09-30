package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;

@Mapper(componentModel = "spring")
public interface SoilCalculationPersistenceMapper {

    // Preenchida no @PrePersist a partir da origem: é só índice de consulta.
    @Mapping(target = "soilAnalysisId", ignore = true)
    SoilCalculationJpaEntity toJpaEntity(SoilCalculation calculation);

    SoilCalculation toDomainEntity(SoilCalculationJpaEntity jpaEntity);
}
