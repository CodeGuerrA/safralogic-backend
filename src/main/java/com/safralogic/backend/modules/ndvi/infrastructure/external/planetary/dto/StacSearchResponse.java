package com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Resposta de /stac/v1/search: só o que o adapter usa de cada cena. */
public record StacSearchResponse(List<Feature> features) {

    public record Feature(String id, Properties properties) {
    }

    public record Properties(String datetime, @JsonProperty("s2:processing_baseline") String processingBaseline) {
    }
}
