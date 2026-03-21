package com.safralogic.backend.modules.visit.api.mapper;

import java.util.Collections;
import java.util.List;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.api.dto.request.DiagnosticItemRequest;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

@Mapper(componentModel = "spring")
public abstract class VisitApiMapper {

    @Autowired
    protected ObjectMapper objectMapper;

    @Mapping(target = "fotos", source = "fotos", qualifiedByName = "jsonToFotoList")
    public abstract VisitResponse toResponse(Visit visit);

    @Mapping(target = "id", source = "agriLibrary.id")
    @Mapping(target = "name", source = "agriLibrary.name")
    @Mapping(target = "type", source = "agriLibrary.type")
    @Mapping(target = "nivel", source = "nivel")
    public abstract DiagnosticItemResponse toDiagnosticItemResponse(VisitDiagnosticItem item);

    public abstract DiagnosticItemDomainRequest toDomainRequest(DiagnosticItemRequest item);

    public abstract List<DiagnosticItemDomainRequest> toDomainRequests(List<DiagnosticItemRequest> items);

    @Named("jsonToFotoList")
    protected List<String> jsonToFotoList(String json) {
        if (json == null || json.isBlank())
            return Collections.emptyList();
        try {
            List<String> raw = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            return raw.stream()
                    .map(this::extractObjectKey)
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String extractObjectKey(String value) {
        if (value != null && value.contains("://")) {
            int lastSlash = value.lastIndexOf('/');
            if (lastSlash >= 0 && lastSlash < value.length() - 1) {
                return value.substring(lastSlash + 1);
            }
        }
        return value;
    }
}
