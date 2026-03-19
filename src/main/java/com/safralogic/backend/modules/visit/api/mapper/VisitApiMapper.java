package com.safralogic.backend.modules.visit.api.mapper;

import java.util.Collections;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticoItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

@Mapper(componentModel = "spring")
public abstract class VisitApiMapper {

    @Autowired
    protected ObjectMapper objectMapper;

    @Mapping(target = "diagnosticos", source = "items")
    @Mapping(target = "fotos", source = "fotos", qualifiedByName = "jsonToFotoList")
    public abstract VisitResponse toResponse(Visit visit);

    public abstract DiagnosticoItemResponse toItemResponse(VisitDiagnosticItem item);

    @Named("jsonToFotoList")
    protected List<String> jsonToFotoList(String json) {
        if (json == null || json.isBlank())
            return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
