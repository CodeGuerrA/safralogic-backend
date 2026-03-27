package com.safralogic.backend.modules.ai.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agroapi")
public record AgroApiProperties(
        String tokenUrl,
        String baseUrl,
        String clientId,
        String clientSecret
) {}
