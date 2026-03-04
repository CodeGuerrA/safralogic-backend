package com.safralogic.backend.modules.agrilibrary.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import io.swagger.v3.oas.annotations.media.Schema;

public record AgriculturalLibraryRequest(

                @Schema(description = "Nome do item na biblioteca", example = "Ferrugem Asiática") @NotBlank(message = "Name is required") @Size(max = 255, message = "Name must be less than 255 characters") String name,

                @Schema(description = "Tipo do item", example = "DISEASE") @NotNull(message = "Type is required") AgriculturalLibraryType type,

                @Schema(description = "ID do usuário do item da biblioteca", example = "1") @NotNull(message = "User ID is required") Long userId) {
}
