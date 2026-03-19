package com.safralogic.backend.modules.visit.application.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateVisitService {

    private final VisitSavePort savePort;
    private final FieldFindPort fieldFindPort;
    private final CycleFindPort cycleFindPort;
    private final FindAgriLibraryPort agriLibraryPort;
    private final ObjectMapper objectMapper;

    public Visit execute(CreateVisitDomainRequest request) {
        log.info("Criando visita: fieldId={}, usuarioId={}", request.fieldId(), request.usuarioId());

        fieldFindPort.findById(request.fieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", request.fieldId()));

        Cycle cycle = cycleFindPort.findActiveByFieldId(request.fieldId())
                .orElseThrow(() -> new VisitBusinessException(VisitErrorCode.VISIT_NO_ACTIVE_CYCLE,
                        "Nenhum ciclo ativo para o talhão: fieldId=" + request.fieldId()));

        String diagnosticosJson = serializeDiagnosticos(request.diagnosticos(), request.usuarioId());

        Visit visit = Visit.builder()
                .fieldId(request.fieldId())
                .cycleId(cycle.getId())
                .usuarioId(request.usuarioId())
                .title(request.title())
                .date(request.date())
                .horaInicio(LocalTime.now())
                .diagnostico(request.diagnostico())
                .atividades(request.atividades())
                .diagnosticos(diagnosticosJson)
                .proximasEtapas(request.proximasEtapas())
                .status(VisitStatus.OPEN)
                .build();

        Visit saved = savePort.save(visit);
        log.info("Visita criada: id={}, fieldId={}", saved.getId(), saved.getFieldId());
        return saved;
    }

    private String serializeDiagnosticos(List<DiagnosticoItem> items, String usuarioId) {
        if (items == null || items.isEmpty()) {
            return "[]";
        }

        List<DiagnosticoItem> denormalized = new ArrayList<>();
        for (DiagnosticoItem item : items) {
            AgriculturalLibrary agriItem = agriLibraryPort.findByIdAndUserId(item.agrilibraryId(), usuarioId)
                    .orElseThrow(() -> new VisitBusinessException(
                            VisitErrorCode.VISIT_AGRILIBRARY_ITEM_NOT_FOUND,
                            "Item da biblioteca não encontrado: id=" + item.agrilibraryId()));
            denormalized.add(new DiagnosticoItem(
                    item.agrilibraryId(),
                    agriItem.getName(),
                    agriItem.getType().name(),
                    item.nivel()));
        }

        try {
            return objectMapper.writeValueAsString(denormalized);
        } catch (JsonProcessingException e) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_CREATE_FAILED,
                    "Erro ao serializar diagnósticos", e);
        }
    }
}
