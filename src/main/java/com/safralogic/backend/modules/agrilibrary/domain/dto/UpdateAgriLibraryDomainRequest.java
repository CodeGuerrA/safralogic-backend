package com.safralogic.backend.modules.agrilibrary.domain.dto;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

/**
 * Request de domínio para atualização de item na biblioteca.
 */
public record UpdateAgriLibraryDomainRequest(
        Long id,
        String name,
        AgriculturalLibraryType type,
        String userId) {
}
