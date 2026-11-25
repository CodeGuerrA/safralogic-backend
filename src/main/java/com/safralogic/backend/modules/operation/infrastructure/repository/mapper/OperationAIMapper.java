package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

/**
 * Mapper exclusivo do módulo de IA para preencher o DTO de operações pendentes.
 * Isola o domínio principal das necessidades específicas do assistente.
 */
@Mapper(componentModel = "spring")
public interface OperationAIMapper {

    @Mapping(target = "id", source = "operation.id")
    @Mapping(target = "type", source = "operation.type.description")
    @Mapping(target = "date", source = "operation.date")
    @Mapping(target = "time", source = "operation.time")
    @Mapping(target = "fieldName", source = "field.fieldName")
    OperationAIPendingResponse toPendingResponse(OperationJpaEntity operation, FieldContext field);
}
