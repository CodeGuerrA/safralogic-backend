package com.safralogic.backend.modules.agrilibrary.domain.dto;

import java.util.UUID;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

/**
 * Request de domínio para criação de item na biblioteca.
 */
public record CreateAgriLibraryDomainRequest(
        String name,
        AgriculturalLibraryType type,
        String userId,
        UUID clientRequestId) {

    /** Criação sem identificador de envio (cliente web). */
    public CreateAgriLibraryDomainRequest(String name, AgriculturalLibraryType type, String userId) {
        this(name, type, userId, null);
    }
}
