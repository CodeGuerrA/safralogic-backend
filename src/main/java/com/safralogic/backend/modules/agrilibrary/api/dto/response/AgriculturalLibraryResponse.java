package com.safralogic.backend.modules.agrilibrary.api.dto.response;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

public record AgriculturalLibraryResponse(
        @Schema(description = "ID do item", example = "1") Long id,

        @Schema(description = "Nome do item", example = "Ferrugem Asiática") String name,

        @Schema(description = "Tipo do item", example = "DISEASE") AgriculturalLibraryType type,

        @Schema(description = "Data de criação", nullable = true) LocalDateTime createdAt,

        @Schema(description = "Data da última alteração; ausente se nunca alterado", nullable = true) LocalDateTime updatedAt) implements Versioned {

    /** Resposta sem datas, para quem monta o item à mão. */
    public AgriculturalLibraryResponse(Long id, String name, AgriculturalLibraryType type) {
        this(id, name, type, null, null);
    }
}
