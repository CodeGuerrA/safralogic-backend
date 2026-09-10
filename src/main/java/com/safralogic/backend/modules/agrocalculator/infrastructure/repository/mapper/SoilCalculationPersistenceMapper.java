package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;

@Mapper(componentModel = "spring")
public interface SoilCalculationPersistenceMapper {

    SoilCalculationJpaEntity toJpaEntity(SoilCalculation calculation);

    SoilCalculation toDomainEntity(SoilCalculationJpaEntity jpaEntity);
}
