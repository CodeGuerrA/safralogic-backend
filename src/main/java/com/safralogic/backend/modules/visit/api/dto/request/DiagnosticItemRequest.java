package com.safralogic.backend.modules.visit.api.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Item diagnóstico vinculado a uma visita técnica")
public record DiagnosticItemRequest(

        @Schema(description = "Nome do item na Biblioteca Agrícola (obrigatório se libraryItemId não for enviado)", example = "Ferrugem Asiática")
        String name,

        @NotNull
        @Schema(description = "Nível de severidade observado", example = "MODERADO")
        @JsonProperty("nivel")
        SeverityLevel severity,

        @Schema(description = "ID do item na Biblioteca Agrícola (opcional). Quando enviado vale mais que o nome: sobrevive a um item renomeado em outro aparelho.", example = "12")
        Long libraryItemId
) {

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "Informe o nome ou o id do item da biblioteca")
    public boolean isIdentified() {
        return libraryItemId != null || (name != null && !name.isBlank());
    }
}
