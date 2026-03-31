package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

/**
 * Mapper exclusivo do módulo de IA para preencher o DTO de operações pendentes.
 * Isola o domínio principal das necessidades específicas do assistente.
 */
@Mapper(componentModel = "spring")
public interface OperationAIMapper {

    @Mapping(target = "id", source = "id")
    @Mapping(target = "type", source = "type.description")
    @Mapping(target = "date", source = "date")
    @Mapping(target = "time", source = "time")
    @Mapping(target = "fieldName", source = "field.identification")
    OperationAIPendingResponse toPendingResponse(OperationJpaEntity entity);
}
