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
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

@Mapper(componentModel = "spring")
public abstract class VisitApiMapper {

    @Autowired
    protected ObjectMapper objectMapper;

    @Mapping(target = "diagnosticos", source = "diagnosticos", qualifiedByName = "jsonToDiagnosticoList")
    @Mapping(target = "fotos", source = "fotos", qualifiedByName = "jsonToFotoList")
    public abstract VisitResponse toResponse(Visit visit);

    @Named("jsonToDiagnosticoList")
    protected List<DiagnosticoItemResponse> jsonToDiagnosticoList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            List<DiagnosticoItem> items = objectMapper.readValue(json, new TypeReference<List<DiagnosticoItem>>() {});
            return items.stream()
                    .map(i -> new DiagnosticoItemResponse(i.agrilibraryId(), i.nome(), i.tipo(), i.nivel()))
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @Named("jsonToFotoList")
    protected List<String> jsonToFotoList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
