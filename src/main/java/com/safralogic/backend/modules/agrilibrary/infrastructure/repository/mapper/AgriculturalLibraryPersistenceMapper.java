package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;

/**
 * Mapper para conversão entre a Entidade de Domínio e a Entidade JPA.
 * Utiliza MapStruct para evitar código repetitivo e manual.
 */
@Mapper(componentModel = "spring")
public interface AgriculturalLibraryPersistenceMapper {

    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    AgriculturalLibraryJpaEntity toJpaEntity(AgriculturalLibrary domain);

    AgriculturalLibrary toDomainEntity(AgriculturalLibraryJpaEntity jpaEntity);
}
