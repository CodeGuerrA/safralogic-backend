package com.safralogic.backend.modules.cycle.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;

@Mapper(componentModel = "spring")
public interface CyclePersistenceMapper {

    CycleJpaEntity toJpaEntity(Cycle cycle);

    Cycle toDomainEntity(CycleJpaEntity jpaEntity);
}
