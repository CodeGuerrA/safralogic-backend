package com.safralogic.backend.modules.ai.api.dto.request;

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Request DTO para enviar mensagens ao Agente de IA")
public record AgentChatRequest(
                @NotBlank(message = "{AgentChatRequest.mensagem.NotBlank}") @Schema(description = "Texto da mensagem para o Agente", example = "Como está a cotação da soja?") String mensagem,
                @Schema(description = "Lista opcional de imagens ou documentos em Base64 para OCR (Visão Computacional)") List<String> images) {
}
