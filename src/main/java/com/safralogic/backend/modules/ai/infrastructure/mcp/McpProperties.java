package com.safralogic.backend.modules.ai.infrastructure.mcp;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp")
public record McpProperties(
                Agronomia agronomia) {

        public record Agronomia(String serverUrl) {
        }
}
