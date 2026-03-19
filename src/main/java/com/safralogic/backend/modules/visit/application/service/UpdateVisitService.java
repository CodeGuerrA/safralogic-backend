package com.safralogic.backend.modules.visit.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final FindAgriLibraryPort agriLibraryPort;
    private final ObjectMapper objectMapper;

    public Visit execute(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = findPort.findById(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        if (request.title() != null) visit.setTitle(request.title());
        if (request.diagnostico() != null) visit.setDiagnostico(request.diagnostico());
        if (request.atividades() != null) visit.setAtividades(request.atividades());
        if (request.proximasEtapas() != null) visit.setProximasEtapas(request.proximasEtapas());

        if (request.diagnosticos() != null) {
            visit.setDiagnosticos(serializeDiagnosticos(request.diagnosticos(), usuarioId));
        }

        Visit saved = savePort.save(visit);
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }

    private String serializeDiagnosticos(List<DiagnosticoItem> items, String usuarioId) {
        List<DiagnosticoItem> denormalized = new ArrayList<>();
        for (DiagnosticoItem item : items) {
            AgriculturalLibrary agriItem = agriLibraryPort.findByIdAndUserId(item.agrilibraryId(), usuarioId)
                    .orElseThrow(() -> new VisitBusinessException(
                            VisitErrorCode.VISIT_AGRILIBRARY_ITEM_NOT_FOUND,
                            "Item não encontrado: id=" + item.agrilibraryId()));
            denormalized.add(new DiagnosticoItem(
                    item.agrilibraryId(),
                    agriItem.getName(),
                    agriItem.getType().name(),
                    item.nivel()));
        }
        try {
            return objectMapper.writeValueAsString(denormalized);
        } catch (JsonProcessingException e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_UPDATE_FAILED,
                    "Erro ao serializar diagnósticos", e);
        }
    }
}
