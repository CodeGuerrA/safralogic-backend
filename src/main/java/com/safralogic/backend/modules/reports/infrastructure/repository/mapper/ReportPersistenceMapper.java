package com.safralogic.backend.modules.reports.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;

@Mapper(componentModel = "spring")
public interface ReportPersistenceMapper {

    /** updated_at é do @PreUpdate: o domínio não o carrega, e o merge o regrava a cada troca de situação. */
    @Mapping(target = "updatedAt", ignore = true)
    // Relatório sem situação (as linhas de antes da geração assíncrona) entra pronto, como o DEFAULT da coluna.
    @Mapping(target = "status", defaultValue = "READY")
    ReportJpaEntity toJpaEntity(Report report);

    Report toDomainEntity(ReportJpaEntity jpaEntity);
}
