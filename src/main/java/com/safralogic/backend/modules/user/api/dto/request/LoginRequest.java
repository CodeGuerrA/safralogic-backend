package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de requisição para login.
 */
public record LoginRequest(

        @Schema(description = "Nome de usuario", example = "joao.silva") @NotBlank(message = "O username é obrigatório") String username,

        @Schema(description = "Senha do usuario", example = "senha123") @NotBlank(message = "A senha é obrigatória") String password,

        @Schema(description = "Quando verdadeiro, solicita sessão offline de longa duração (uso no app mobile, para trabalhar sem sinal). Omitido ou falso mantém a sessão normal", example = "false") Boolean offlineAccess) {

    /**
     * Construtor de compatibilidade: login sem sessão offline (comportamento do web).
     */
    public LoginRequest(String username, String password) {
        this(username, password, null);
    }
}
