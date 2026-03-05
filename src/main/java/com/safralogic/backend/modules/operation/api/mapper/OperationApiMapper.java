package com.safralogic.backend.modules.operation.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.UpdateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.operation.domain.dto.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

@Mapper(componentModel = "spring")
public interface OperationApiMapper {

    CreateOperationDomainRequest toDomainRequest(CreateOperationRequest request);

    @Mapping(target = "id", source = "id")
    UpdateOperationDomainRequest toDomainRequest(Long id, UpdateOperationRequest request);

    OperationResponse toResponse(Operation operation);
}
