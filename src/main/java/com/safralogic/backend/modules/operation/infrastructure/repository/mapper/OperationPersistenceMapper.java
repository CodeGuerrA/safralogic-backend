package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

@Mapper(componentModel = "spring")
public interface OperationPersistenceMapper {

    Operation toDomain(OperationJpaEntity jpaEntity);

    OperationJpaEntity toJpaEntity(Operation domainEntity);
}
