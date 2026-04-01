package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AgrofitClasseCategoriaResponse(
        @JsonProperty("nome") String nome) {
}
