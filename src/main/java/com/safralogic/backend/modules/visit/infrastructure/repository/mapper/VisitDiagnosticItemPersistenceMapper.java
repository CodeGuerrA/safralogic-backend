package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitDiagnosticItemJpaEntity;

@Mapper(componentModel = "spring")
public interface VisitDiagnosticItemPersistenceMapper {

    @Mapping(target = "visit", ignore = true)
    VisitDiagnosticItemJpaEntity toJpaEntity(VisitDiagnosticItem item);

    /** Nome e tipo da biblioteca moram em outro módulo: o {@code VisitLibraryNameEnricher} os preenche depois. */
    @Mapping(target = "agriLibraryName", ignore = true)
    @Mapping(target = "agriLibraryType", ignore = true)
    VisitDiagnosticItem toDomainEntity(VisitDiagnosticItemJpaEntity jpaEntity);
}
