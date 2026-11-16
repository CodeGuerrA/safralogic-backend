package com.safralogic.backend.modules.alert.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.alert.api.dto.response.AlertResponse;
import com.safralogic.backend.modules.alert.domain.entity.Alert;

@Mapper(componentModel = "spring")
public interface AlertApiMapper {

    @Mapping(target = "read", expression = "java(!alert.isUnread())")
    @Mapping(target = "resolved", expression = "java(!alert.isOpen())")
    AlertResponse toResponse(Alert alert);
}
