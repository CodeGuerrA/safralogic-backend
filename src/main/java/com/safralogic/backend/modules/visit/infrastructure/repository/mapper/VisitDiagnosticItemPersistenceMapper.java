package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitDiagnosticItemJpaEntity;

@Mapper(componentModel = "spring", uses = { AgriculturalLibraryPersistenceMapper.class })
public interface VisitDiagnosticItemPersistenceMapper {

    @Mapping(target = "visit", ignore = true)
    VisitDiagnosticItemJpaEntity toJpaEntity(VisitDiagnosticItem item);

    VisitDiagnosticItem toDomainEntity(VisitDiagnosticItemJpaEntity jpaEntity);
}
