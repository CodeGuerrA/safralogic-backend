package com.safralogic.backend.modules.ai.api.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.safralogic.backend.modules.soilanalysis.application.validator.SoilAnalysisPdfValidator;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/**
 * Entrada do chat. A mensagem é obrigatória quando não há arquivo. O anexo (base64) tem o mesmo teto
 * do upload de laudo (15 MB decodificados = 4 caracteres para cada 3 bytes).
 */
public record ChatRequest(
        @Size(max = ChatRequest.MAX_MESSAGE_CHARS, message = "A mensagem passa do tamanho máximo.") String message,
        @Size(max = ChatRequest.MAX_BASE64_CHARS, message = "O arquivo passa do tamanho máximo.") String fileBase64,
        String mimeType) {

    public static final int MAX_MESSAGE_CHARS = 4000;
    public static final int MAX_BASE64_CHARS = (int) (((SoilAnalysisPdfValidator.MAX_BYTES + 2) / 3) * 4);

    @JsonIgnore
    @AssertTrue(message = "Informe a mensagem.")
    public boolean isMessageOrFilePresent() {
        return (message != null && !message.isBlank()) || (fileBase64 != null && !fileBase64.isEmpty());
    }
}
