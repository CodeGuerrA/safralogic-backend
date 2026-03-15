package com.safralogic.backend.modules.user.domain.dto;

/**
 * Resultado do login. Sealed interface com dois estados possíveis:
 * sucesso com tokens, ou troca de senha obrigatória.
 * O switch exhaustive no controller garante tratamento de todos os casos.
 */
public sealed interface AuthLoginResult
        permits AuthLoginResult.Success, AuthLoginResult.PasswordChangeRequired {

    record Success(
            String accessToken,
            String refreshToken,
            Long expiresIn) implements AuthLoginResult {
    }

    record PasswordChangeRequired(String userId) implements AuthLoginResult {
    }
}
