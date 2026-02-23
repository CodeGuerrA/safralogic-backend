package com.safralogic.backend.modules.user.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de resposta para login.
 */
public record LoginResponse(

        @Schema(description = "Indica se o login foi bem sucedido") boolean isSuccess,

        @Schema(description = "Indica se o usuario precisa definir senha permanente") boolean isPasswordChangeRequired,

        @Schema(description = "Token de acesso JWT") String accessToken,

        @Schema(description = "Token de refresh") String refreshToken,

        @Schema(description = "Tempo de expiracao do token em segundos") Long expiresIn) {

    public static LoginResponse success(String accessToken, String refreshToken, Long expiresIn) {
        return new LoginResponse(true, false, accessToken, refreshToken, expiresIn);
    }

    public static LoginResponse passwordChangeRequired() {
        return new LoginResponse(false, true, null, null, null);
    }
}
