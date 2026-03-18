package com.safralogic.backend.modules.cycle.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

@Mapper(componentModel = "spring")
public interface CyclePersistenceMapper {

    @Mapping(target = "field", source = "fieldId")
    CycleJpaEntity toJpaEntity(Cycle cycle);

    @Mapping(target = "fieldId", source = "jpaEntity.field.id")
    Cycle toDomainEntity(CycleJpaEntity jpaEntity);

    default FieldJpaEntity mapFieldIdToEntity(Long fieldId) {
        if (fieldId == null) return null;
        return FieldJpaEntity.builder().id(fieldId).build();
    }
}
