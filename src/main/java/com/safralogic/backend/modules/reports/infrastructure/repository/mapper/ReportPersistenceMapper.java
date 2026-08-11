package com.safralogic.backend.modules.reports.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;

@Mapper(componentModel = "spring")
public interface ReportPersistenceMapper {

    ReportJpaEntity toJpaEntity(Report report);

    Report toDomainEntity(ReportJpaEntity jpaEntity);
}
