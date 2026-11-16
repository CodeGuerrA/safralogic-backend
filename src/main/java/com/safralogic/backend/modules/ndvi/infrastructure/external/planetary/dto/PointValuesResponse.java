package com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Resposta de /data/v1/item/point: valores na ordem de {@code band_names} (ex.: "B04_b1"). */
public record PointValuesResponse(List<Double> values, @JsonProperty("band_names") List<String> bandNames) {
}
