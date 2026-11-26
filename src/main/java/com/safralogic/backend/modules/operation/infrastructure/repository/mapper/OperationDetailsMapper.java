package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

/** Os nomes de talhão, fazenda e produtor vêm do módulo de talhões ({@link FieldContext}), não de uma junção. */
@Mapper(componentModel = "spring")
public interface OperationDetailsMapper {

    @Mapping(target = "type", source = "operation.type.description")
    @Mapping(target = "date", source = "operation.date")
    @Mapping(target = "time", source = "operation.time")
    @Mapping(target = "status", source = "operation.status.description")
    @Mapping(target = "fieldName", source = "field.fieldName")
    @Mapping(target = "farmName", source = "field.farmName")
    @Mapping(target = "city", source = "field.city")
    @Mapping(target = "state", source = "field.state")
    @Mapping(target = "producerName", source = "field.producerName")
    OperationResponseDetails toDetails(OperationJpaEntity operation, FieldContext field);
}
