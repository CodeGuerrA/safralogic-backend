package com.safralogic.backend.modules.field.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import com.safralogic.backend.modules.field.api.dto.response.FieldResponse;
import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Mapper MapStruct para conversão entre a Entidade de Domínio e o Response DTO.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FieldApiMapper {

    FieldResponse toResponse(Field field);
}
