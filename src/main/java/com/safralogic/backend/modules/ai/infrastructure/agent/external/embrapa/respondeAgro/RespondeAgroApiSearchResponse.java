package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RespondeAgroApiSearchResponse(Hits hits) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hits(List<Hit> hits) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hit(@JsonProperty("_source") Source source) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Source(
            String question,
            String answer,
            String book,
            String chapter,
            int year,
            String epub,
            String pdf) {
    }
}
