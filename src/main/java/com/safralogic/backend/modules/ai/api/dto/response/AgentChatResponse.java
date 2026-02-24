package com.safralogic.backend.modules.ai.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Response DTO com a resposta do Agente de IA")
public record AgentChatResponse(
        @Schema(description = "Resposta do Agente", example = "A cotação está...") String resposta) {
}
