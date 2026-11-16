package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** Token do link recebido por e-mail (confirmar ou cancelar a troca de e-mail). */
public record EmailChangeTokenRequest(
        @Schema(description = "Token do link enviado por e-mail")
        @NotBlank(message = "O token é obrigatório")
        @Size(max = 128, message = "Token inválido")
        String token
) {
}
