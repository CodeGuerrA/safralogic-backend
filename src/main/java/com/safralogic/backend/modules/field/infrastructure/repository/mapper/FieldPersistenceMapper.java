package com.safralogic.backend.modules.field.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

/**
 * Mapper MapStruct para conversão entre a Entidade de Domínio e a Entidade JPA.
 */
@Mapper(componentModel = "spring")
public interface FieldPersistenceMapper {

    @Mapping(target = "farm", source = "farmId")
    @Mapping(target = "operations", ignore = true)
    FieldJpaEntity toJpaEntity(Field field);

    @Mapping(target = "farmId", source = "jpaEntity.farm.id")
    Field toDomainEntity(FieldJpaEntity jpaEntity);

    /**
     * Método auxiliar para converter o ID da fazenda em uma entidade JPA.
     * Permite que o MapStruct instancie a entidade corretamente.
     */
    default FarmJpaEntity mapFarmIdToEntity(Long farmId) {
        if (farmId == null) {
            return null;
        }
        return FarmJpaEntity.builder()
                .id(farmId)
                .build();
    }
}
