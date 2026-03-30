package com.safralogic.backend.modules.field.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

@Mapper(componentModel = "spring")
public interface FieldMapperDetails {

    @Mapping(target = "identification", source = "identification")
    @Mapping(target = "area", source = "area")
    @Mapping(target = "currentCrop", source = "currentCrop")
    @Mapping(target = "soilType", source = "soilType")
    FieldResponseDetails toDetails(FieldJpaEntity entity);
}
