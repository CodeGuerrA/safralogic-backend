package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgrofitPragaResponse(
        @JsonProperty("nome") String nome) {
}
