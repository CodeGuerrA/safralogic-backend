package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

@Mapper(componentModel = "spring", uses = { VisitDiagnosticItemPersistenceMapper.class })
public interface VisitPersistenceMapper {

    VisitJpaEntity toJpaEntity(Visit visit);

    Visit toDomainEntity(VisitJpaEntity jpaEntity);

    /** A coluna guarda a lista de fotos como texto; a conversão é do {@link VisitPhotoListCodec}. */
    default List<String> photoKeys(String photosJson) {
        return VisitPhotoListCodec.toKeys(photosJson);
    }

    default String photosJson(List<String> photoKeys) {
        return VisitPhotoListCodec.toJson(photoKeys);
    }
}
