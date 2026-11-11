package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;

/**
 * Formato da coluna de fotos da visita: um array JSON de chaves de objeto (por exemplo
 * {@code ["fotos/abc.jpg"]}). Fonte única da leitura e da escrita desse texto, usada pelo
 * {@link VisitPersistenceMapper}; o domínio só conhece a lista.
 */
final class VisitPhotoListCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> KEYS = new TypeReference<>() {
    };

    private VisitPhotoListCodec() {
    }

    /**
     * Chaves de objeto gravadas na coluna. Foto antiga guardava a URL inteira do MinIO e sai como chave.
     * Texto que não é uma lista lança {@link IllegalStateException}: devolver vazio faria a próxima
     * gravação sobrescrever a coluna e perder o que estava lá.
     */
    static List<String> toKeys(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> stored = MAPPER.readValue(json, KEYS);
            return stored == null ? List.of() : stored.stream().map(ObjectKeyUtils::extractObjectKey).toList();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Lista de fotos da visita ilegível", e);
        }
    }

    /** Lista vazia grava nulo, que é como a coluna fica numa visita que nunca teve foto. */
    static String toJson(List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(keys);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Lista de fotos da visita não serializável", e);
        }
    }
}
