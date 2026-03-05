package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

@Mapper(componentModel = "spring")
public interface OperationPersistenceMapper {

    @Mapping(target = "fieldId", source = "jpaEntity.field.id")
    Operation toDomain(OperationJpaEntity jpaEntity);

    @Mapping(target = "field", source = "fieldId")
    OperationJpaEntity toJpaEntity(Operation domainEntity);

    /**
     * Método auxiliar para converter o ID do talhão em uma entidade JPA.
     * Permite que o MapStruct instancie a entidade corretamente.
     */
    default FieldJpaEntity mapFieldIdToEntity(Long fieldId) {
        if (fieldId == null) {
            return null;
        }
        return FieldJpaEntity.builder()
                .id(fieldId)
                .build();
    }
}
