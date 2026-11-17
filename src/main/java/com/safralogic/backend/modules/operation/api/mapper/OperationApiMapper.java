package com.safralogic.backend.modules.operation.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.UpdateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

@Mapper(componentModel = "spring")
public interface OperationApiMapper {

    @Mapping(target = "userId", source = "userId")
    CreateOperationDomainRequest toDomainRequest(CreateOperationRequest request, String userId);

    @Mapping(target = "id", source = "id")
    @Mapping(target = "userId", source = "userId")
    @Mapping(target = "cost", expression = "java(request.cost() == null ? null : request.cost().amount())")
    @Mapping(target = "clearCost", expression = "java(request.cost() != null && request.cost().amount() == null)")
    UpdateOperationDomainRequest toDomainRequest(Long id, UpdateOperationRequest request, String userId);

    @Mapping(target = "zarc", source = "zarcProof")
    OperationResponse toResponse(Operation operation);
}
