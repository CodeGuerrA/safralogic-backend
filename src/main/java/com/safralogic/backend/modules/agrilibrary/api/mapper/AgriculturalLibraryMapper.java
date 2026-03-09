package com.safralogic.backend.modules.agrilibrary.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.agrilibrary.api.dto.request.AgriculturalLibraryRequest;
import com.safralogic.backend.modules.agrilibrary.api.dto.response.AgriculturalLibraryResponse;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

@Mapper(componentModel = "spring")
public interface AgriculturalLibraryMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", source = "userId")
    AgriculturalLibrary toEntity(AgriculturalLibraryRequest request, String userId);

    AgriculturalLibraryResponse toResponse(AgriculturalLibrary entity);
}
