package com.safralogic.backend.modules.ai.infrastructure.adapter.mcp;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp")
public record McpProperties(
                Agronomia agronomia) {

        public record Agronomia(String serverUrl) {
        }
}
