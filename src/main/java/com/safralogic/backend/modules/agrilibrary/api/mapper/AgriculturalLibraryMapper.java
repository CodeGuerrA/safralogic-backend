package com.safralogic.backend.modules.agrilibrary.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.agrilibrary.api.dto.request.AgriculturalLibraryRequest;
import com.safralogic.backend.modules.agrilibrary.api.dto.response.AgriculturalLibraryResponse;
import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.dto.UpdateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

@Mapper(componentModel = "spring")
public interface AgriculturalLibraryMapper {

    @Mapping(target = "userId", source = "userId")
    CreateAgriLibraryDomainRequest toCreateRequest(AgriculturalLibraryRequest request, String userId);

    @Mapping(target = "id", source = "id")
    @Mapping(target = "userId", source = "userId")
    UpdateAgriLibraryDomainRequest toUpdateRequest(Long id, AgriculturalLibraryRequest request, String userId);

    AgriculturalLibraryResponse toResponse(AgriculturalLibrary entity);
}
