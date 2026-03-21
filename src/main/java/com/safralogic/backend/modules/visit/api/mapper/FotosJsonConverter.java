package com.safralogic.backend.modules.visit.api.mapper;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;

import lombok.RequiredArgsConstructor;

/**
 * Conversor JSON ↔ List&lt;String&gt; para o campo fotos.
 * Registrado via MapStruct {@code uses} — o mapper permanece puro.
 */
@Component
@RequiredArgsConstructor
public class FotosJsonConverter {

    private final ObjectMapper objectMapper;

    public List<String> jsonToFotoList(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<String> raw = objectMapper.readValue(json, new TypeReference<>() {});
            return raw.stream()
                    .map(ObjectKeyUtils::extractObjectKey)
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
