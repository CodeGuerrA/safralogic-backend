package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitDiagnosticItemJpaEntity;

@Mapper(componentModel = "spring")
public interface VisitDiagnosticItemPersistenceMapper {

    @Mapping(target = "visit", ignore = true)
    @Mapping(target = "agriLibrary", expression = "java(libraryReference(item.getAgriLibraryId()))")
    VisitDiagnosticItemJpaEntity toJpaEntity(VisitDiagnosticItem item);

    @Mapping(target = "agriLibraryId", source = "agriLibrary.id")
    @Mapping(target = "agriLibraryName", source = "agriLibrary.name")
    @Mapping(target = "agriLibraryType", source = "agriLibrary.type")
    VisitDiagnosticItem toDomainEntity(VisitDiagnosticItemJpaEntity jpaEntity);

    /** Só o id basta: a coluna é a chave estrangeira, e o Hibernate resolve a linha pelo id ao gravar. */
    default AgriculturalLibraryJpaEntity libraryReference(Long id) {
        if (id == null) {
            return null;
        }
        AgriculturalLibraryJpaEntity reference = new AgriculturalLibraryJpaEntity();
        reference.setId(id);
        return reference;
    }
}
