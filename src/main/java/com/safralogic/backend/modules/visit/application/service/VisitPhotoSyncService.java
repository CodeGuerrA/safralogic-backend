package com.safralogic.backend.modules.visit.application.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class VisitPhotoSyncService {

    private final StorageDeletePort storageDeletePort;
    private final ObjectMapper objectMapper;

    public void sync(Visit visit, List<String> remainingKeys) {
        try {
            String currentJson = visit.getFotos() != null ? visit.getFotos() : "[]";
            List<String> currentKeys = objectMapper.readValue(currentJson, new TypeReference<List<String>>() {});

            List<String> normalizedCurrentKeys = currentKeys.stream()
                    .map(ObjectKeyUtils::extractObjectKey)
                    .toList();

            Set<String> remainingSet = new HashSet<>(remainingKeys);
            List<String> removedKeys = normalizedCurrentKeys.stream()
                    .filter(key -> !remainingSet.contains(key))
                    .toList();

            visit.addFoto(objectMapper.writeValueAsString(remainingKeys));

            removedKeys.forEach(this::deleteSilently);
        } catch (Exception e) {
            log.error("Erro ao processar atualização de fotos", e);
        }
    }

    private void deleteSilently(String key) {
        try {
            storageDeletePort.delete(key);
            log.info("Foto removida do storage: {}", key);
        } catch (Exception e) {
            log.warn("Falha ao remover foto do storage (objeto órfão): {}", key, e);
        }
    }
}
