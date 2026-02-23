package com.safralogic.backend.modules.user.domain.dto;

public record AuthTokenResult(
                String accessToken,
                String refreshToken,
                Long expiresIn) {
}
