package com.safralogic.backend.modules.agrilibrary.domain.dto;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

/**
 * Request de domínio para criação de item na biblioteca.
 */
public record CreateAgriLibraryDomainRequest(
        String name,
        AgriculturalLibraryType type,
        String userId) {
}
