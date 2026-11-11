package com.safralogic.backend.modules.visit.application.util;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;

/**
 * Fonte única de leitura e escrita da lista de fotos da visita, que a coluna guarda como um
 * array JSON de chaves de objeto (por exemplo {@code ["fotos/abc.jpg"]}). Fotos antigas
 * guardavam a URL inteira do MinIO: {@link #keys} e {@link #keysOrEmpty} devolvem sempre a chave.
 */
public final class VisitPhotoList {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> LIST = new TypeReference<>() {
    };

    private VisitPhotoList() {
    }

    /** Lista como está gravada, sem normalizar; lança {@link IllegalStateException} se o JSON não for uma lista de textos. */
    public static List<String> stored(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return new ArrayList<>(MAPPER.readValue(json, LIST));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Lista de fotos ilegível", e);
        }
    }

    /** Chaves de objeto da lista; lança {@link IllegalStateException} se o JSON não for legível. */
    public static List<String> keys(String json) {
        return stored(json).stream().map(ObjectKeyUtils::extractObjectKey).toList();
    }

    /** Como {@link #keys}, mas JSON ilegível vira lista vazia (leitura para exibir ou conferir posse). */
    public static List<String> keysOrEmpty(String json) {
        try {
            return keys(json);
        } catch (IllegalStateException unreadable) {
            return List.of();
        }
    }

    public static String toJson(List<String> keys) {
        try {
            return MAPPER.writeValueAsString(keys);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Lista de fotos não serializável", e);
        }
    }
}
