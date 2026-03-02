package com.safralogic.backend.modules.farm.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de requisição para atualização de fazenda.
 */
public record UpdateFarmRequest(

        @Schema(description = "Novo nome da fazenda", example = "Fazenda Boa Vista Renovada") @NotBlank(message = "O nome da fazenda é obrigatório") @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres") String name,

        @Schema(description = "Nova cidade onde a fazenda está localizada", example = "Araguari") @NotBlank(message = "A cidade é obrigatória") @Size(min = 2, max = 100, message = "A cidade deve ter entre 2 e 100 caracteres") String city,

        @Schema(description = "Novo estado (UF) onde a fazenda está localizada", example = "GO") @NotBlank(message = "O estado é obrigatório") @Pattern(regexp = "^[A-Z]{2}$", message = "O estado deve ser uma UF válida com 2 letras maiúsculas") String state) {
}
