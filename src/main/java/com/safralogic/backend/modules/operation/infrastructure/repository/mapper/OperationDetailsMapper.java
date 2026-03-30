package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

@Mapper(componentModel = "spring")
public interface OperationDetailsMapper {

    @Mapping(target = "tipo", source = "type.description")
    @Mapping(target = "data", source = "date")
    @Mapping(target = "hora", source = "time")
    @Mapping(target = "nomeTalhao", source = "field.identification")
    @Mapping(target = "nomeFazenda", source = "field.farm.name")
    @Mapping(target = "cidade", source = "field.farm.city")
    @Mapping(target = "estado", source = "field.farm.state")
    @Mapping(target = "nomeProdutor", source = "field.farm.producer.name")
    OperationResponseDetails toDetails(OperationJpaEntity entity);
}
