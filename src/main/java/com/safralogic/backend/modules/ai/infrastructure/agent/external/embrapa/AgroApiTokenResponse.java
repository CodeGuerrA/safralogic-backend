package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AgroApiTokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("expires_in") long expiresIn
) {}
