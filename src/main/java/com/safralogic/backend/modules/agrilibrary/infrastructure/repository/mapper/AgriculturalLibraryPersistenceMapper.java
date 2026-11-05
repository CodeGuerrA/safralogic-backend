package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;

/**
 * Mapper para conversão entre a Entidade de Domínio e a Entidade JPA.
 * Utiliza MapStruct para evitar código repetitivo e manual.
 */
@Mapper(componentModel = "spring")
public interface AgriculturalLibraryPersistenceMapper {

    AgriculturalLibraryJpaEntity toJpaEntity(AgriculturalLibrary domain);

    AgriculturalLibrary toDomainEntity(AgriculturalLibraryJpaEntity jpaEntity);
}
