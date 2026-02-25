package com.safralogic.backend.modules.ai.infrastructure.adapter.functions.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record AgronomicExpertRequest(
                @JsonProperty(required = true) @JsonPropertyDescription("Os dados extraídos da requisição do usuário necessários para realizar a operação (cálculo, interpretação, pesquisa de referência teórica) com a ferramenta MCP.") String contextData) {
}
