package com.safralogic.backend.modules.visit.api.mapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticoItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

@Mapper(componentModel = "spring")
public abstract class VisitApiMapper {

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected FindAgriLibraryPort findAgriLibraryPort;

    @Mapping(target = "diagnosticos", expression = "java(mapItems(visit))")
    @Mapping(target = "fotos", source = "fotos", qualifiedByName = "jsonToFotoList")
    public abstract VisitResponse toResponse(Visit visit);

    protected List<DiagnosticoItemResponse> mapItems(Visit visit) {
        if (visit == null || visit.getItems() == null) return Collections.emptyList();
        List<DiagnosticoItemResponse> result = new ArrayList<>();
        String userId = visit.getUsuarioId();
        for (VisitDiagnosticItem item : visit.getItems()) {
            result.add(toItemResponse(item, userId));
        }
        return result;
    }

    protected DiagnosticoItemResponse toItemResponse(VisitDiagnosticItem item, String userId) {
        if (item == null) return null;
        String nome = null;
        String tipo = null;
        if (userId != null && item.getAgrilibraryId() != null) {
            try {
                Optional<AgriculturalLibrary> lib = findAgriLibraryPort.findByIdAndUserId(item.getAgrilibraryId(), userId);
                if (lib.isPresent()) {
                    nome = lib.get().getName();
                    tipo = lib.get().getType() != null ? lib.get().getType().name() : null;
                }
            } catch (Exception e) {
                // Item not found in catalog — return without enrichment
            }
        }
        return new DiagnosticoItemResponse(item.getAgrilibraryId(), item.getNivel(), nome, tipo);
    }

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
