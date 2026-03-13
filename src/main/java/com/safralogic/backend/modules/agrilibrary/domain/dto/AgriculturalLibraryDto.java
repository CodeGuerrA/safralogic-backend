package com.safralogic.backend.modules.agrilibrary.domain.dto;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

/**
 * DOMAIN DTO: Record puro para transportar os dados dentro da aplicação.
 * Zero anotações de framework (sem Swagger ou Validation).
 */
public record AgriculturalLibraryDto(
        Long id,
        String name,
        AgriculturalLibraryType type,
        String userId) {
}
