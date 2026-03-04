package com.safralogic.backend.modules.agrilibrary.api.dto.response;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import io.swagger.v3.oas.annotations.media.Schema;

public record AgriculturalLibraryResponse(
        @Schema(description = "ID do item", example = "1") Long id,

        @Schema(description = "Nome do item", example = "Ferrugem Asiática") String name,

        @Schema(description = "Tipo do item", example = "DISEASE") AgriculturalLibraryType type) {
}
