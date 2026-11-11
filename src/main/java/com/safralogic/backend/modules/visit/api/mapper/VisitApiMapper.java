package com.safralogic.backend.modules.visit.api.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.visit.api.dto.request.DiagnosticItemRequest;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

@Mapper(componentModel = "spring", uses = PhotosJsonConverter.class)
public interface VisitApiMapper {

    VisitResponse toResponse(Visit visit);

    @Mapping(target = "id", source = "agriLibraryId")
    @Mapping(target = "name", source = "agriLibraryName")
    @Mapping(target = "type", source = "agriLibraryType")
    DiagnosticItemResponse toDiagnosticItemResponse(VisitDiagnosticItem item);

    DiagnosticItemDomainRequest toDomainRequest(DiagnosticItemRequest item);

    List<DiagnosticItemDomainRequest> toDomainRequests(List<DiagnosticItemRequest> items);
}
