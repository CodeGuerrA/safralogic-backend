package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

@Mapper(componentModel = "spring", uses = { VisitDiagnosticItemPersistenceMapper.class })
public interface VisitPersistenceMapper {

    VisitJpaEntity toJpaEntity(Visit visit);

    Visit toDomainEntity(VisitJpaEntity jpaEntity);
}
