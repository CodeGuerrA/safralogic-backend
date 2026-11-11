package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

@Mapper(componentModel = "spring")
public interface OperationDetailsMapper {

    @Mapping(target = "type", source = "type.description")
    @Mapping(target = "date", source = "date")
    @Mapping(target = "fieldName", source = "field.identification")
    @Mapping(target = "farmName", source = "field.farm.name")
    @Mapping(target = "city", source = "field.farm.city")
    @Mapping(target = "state", source = "field.farm.state")
    @Mapping(target = "producerName", source = "field.farm.producer.name")
    OperationResponseDetails toDetails(OperationJpaEntity entity);
}
