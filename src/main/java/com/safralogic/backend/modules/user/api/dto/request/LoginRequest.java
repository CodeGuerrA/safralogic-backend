package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de requisição para login.
 */
public record LoginRequest(

        @Schema(description = "Nome de usuario", example = "joao.silva") @NotBlank(message = "O username é obrigatório") String username,

        @Schema(description = "Senha do usuario", example = "senha123") @NotBlank(message = "A senha é obrigatória") String password) {
}
