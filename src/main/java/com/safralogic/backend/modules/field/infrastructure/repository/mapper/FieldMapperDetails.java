package com.safralogic.backend.modules.field.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

@Component
@Mapper(componentModel = "spring")
public interface FieldMapperDetails {

    FieldResponseDetails toDetails(FieldJpaEntity entity);
}
