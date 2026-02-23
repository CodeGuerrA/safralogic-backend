package com.safralogic.backend.modules.user.api.dto.request;

import com.safralogic.backend.modules.user.domain.enums.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Request para atribuicao de role a um usuario.
 */
public record AssignRoleRequest(
        @Schema(description = "Role a ser atribuida. AGRONOMO = acesso administrativo, DEV = acesso total.", example = "AGRONOMO")
        @NotNull(message = "A role e obrigatoria")
        UserRole role
) {
}
