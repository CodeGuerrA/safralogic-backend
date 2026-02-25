package com.safralogic.backend.modules.ai.infrastructure.adapter.functions.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record ReviewerRequest(
        @JsonProperty(required = true) @JsonPropertyDescription("A resposta em texto bruto contendo apenas os passos e o resultado do cálculo agronômico gerado pela ferramenta de cálculo.") String calculationResultData) {
}
