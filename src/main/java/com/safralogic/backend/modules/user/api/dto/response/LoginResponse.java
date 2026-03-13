package com.safralogic.backend.modules.user.api.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de resposta para login.
 *
 * IMPORTANTE: Os campos boolean com prefixo "is" recebem @JsonProperty
 * explícito
 * para garantir que Jackson serialize com o nome exato do campo, evitando
 * que o prefixo "is" seja removido automaticamente (ex: isSuccess → success).
 */
public record LoginResponse(

        @JsonProperty("isSuccess") @Schema(description = "Indica se o login foi bem sucedido") boolean isSuccess,

        @JsonProperty("isPasswordChangeRequired") @Schema(description = "Indica se o usuario precisa definir senha permanente") boolean isPasswordChangeRequired,

        @Schema(description = "ID do usuario no Keycloak (presente apenas quando isPasswordChangeRequired=true)") String userId,

        @Schema(description = "Token de acesso JWT") String accessToken,

        @Schema(description = "Token de refresh") String refreshToken,

        @Schema(description = "Tempo de expiracao do token em segundos") Long expiresIn) {

    public static LoginResponse success(String accessToken, String refreshToken, Long expiresIn) {
        return new LoginResponse(true, false, null, accessToken, refreshToken, expiresIn);
    }

    public static LoginResponse passwordChangeRequired(String userId) {
        return new LoginResponse(false, true, userId, null, null, null);
    }
}
