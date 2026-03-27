package com.safralogic.backend.modules.ai.api.dto.request;

public record ChatRequest(String message, String fileBase64, String mimeType) {
}
