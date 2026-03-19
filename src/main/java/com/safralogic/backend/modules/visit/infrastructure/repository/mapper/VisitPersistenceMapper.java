package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitDiagnosticItemJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

@Mapper(componentModel = "spring")
public interface VisitPersistenceMapper {

    @Mapping(target = "field", source = "fieldId")
    @Mapping(target = "cycle", source = "cycleId")
    @Mapping(target = "diagnosticoItems", source = "items")
    VisitJpaEntity toJpaEntity(Visit visit);

    @Mapping(target = "fieldId", source = "jpaEntity.field.id")
    @Mapping(target = "cycleId", source = "jpaEntity.cycle.id")
    @Mapping(target = "items", source = "diagnosticoItems")
    Visit toDomainEntity(VisitJpaEntity jpaEntity);

    @Mapping(target = "visit", ignore = true)
    VisitDiagnosticItemJpaEntity toItemJpaEntity(VisitDiagnosticItem item);

    VisitDiagnosticItem toItemDomain(VisitDiagnosticItemJpaEntity jpaItem);

    @AfterMapping
    default void linkItems(@MappingTarget VisitJpaEntity entity) {
        if (entity.getDiagnosticoItems() != null) {
            entity.getDiagnosticoItems().forEach(item -> item.setVisit(entity));
        }
    }

    default FieldJpaEntity mapFieldId(Long fieldId) {
        if (fieldId == null)
            return null;
        return FieldJpaEntity.builder().id(fieldId).build();
    }

    default CycleJpaEntity mapCycleId(Long cycleId) {
        if (cycleId == null)
            return null;
        return CycleJpaEntity.builder().id(cycleId).build();
    }
}
