package com.safralogic.backend.modules.field.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

/**
 * Mapper MapStruct para conversão entre a Entidade de Domínio e a Entidade JPA.
 */
@Mapper(componentModel = "spring")
public interface FieldPersistenceMapper {

    FieldJpaEntity toJpaEntity(Field field);

    Field toDomainEntity(FieldJpaEntity jpaEntity);
}
