package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;
    private final FindAgriLibraryPort agriLibraryPort;
    private final MinioStorageService minioStorageService;
    private final ObjectMapper objectMapper;

    public Visit execute(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = findPort.findById(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        if (visit.getStatus() == VisitStatus.FINALIZED) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_ALREADY_FINALIZED,
                    "Visita já finalizada não pode ser editada: id=" + request.id());
        }

        visit.update(
                request.title(),
                request.diagnostico(),
                request.atividades(),
                request.proximasEtapas());

        if (request.diagnosticItems() != null) {
            Set<VisitDiagnosticItem> newItems = new HashSet<>();
            request.diagnosticItems().forEach(item ->
                    agriLibraryPort.findByNameAndUserId(item.name(), usuarioId)
                            .map(library -> VisitDiagnosticItem.builder()
                                    .agriLibrary(library)
                                    .nivel(item.nivel())
                                    .build())
                            .ifPresent(newItems::add));
            visit.setDiagnosticItems(newItems);
        }

        if (request.fotos() != null) {
            updateFotos(visit, request.fotos());
        }

        Visit saved = savePort.save(visit);
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }

    private void updateFotos(Visit visit, List<String> remainingKeys) {
        try {
            String currentJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> currentKeys = objectMapper.readValue(currentJson,
                    new TypeReference<List<String>>() {});

            List<String> normalizedCurrentKeys = currentKeys.stream()
                    .map(minioStorageService::extractObjectKey)
                    .toList();

            Set<String> remainingSet = new HashSet<>(remainingKeys);
            List<String> removedKeys = normalizedCurrentKeys.stream()
                    .filter(key -> !remainingSet.contains(key))
                    .toList();

            String newJson = objectMapper.writeValueAsString(remainingKeys);
            visit.addFoto(newJson);

            for (String key : removedKeys) {
                try {
                    minioStorageService.delete(key);
                    log.info("Foto removida do MinIO: {}", key);
                } catch (Exception e) {
                    log.warn("Falha ao remover foto do MinIO (objeto órfão): {}", key, e);
                }
            }
        } catch (Exception e) {
            log.error("Erro ao processar atualização de fotos", e);
        }
    }
}
