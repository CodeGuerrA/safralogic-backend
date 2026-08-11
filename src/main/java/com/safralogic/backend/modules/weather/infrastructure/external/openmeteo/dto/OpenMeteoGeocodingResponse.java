package com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Resposta do geocoding. {@code admin1} traz o nome do estado por extenso
 * ("Minas Gerais"), usado para desempatar cidades homônimas.
 */
public record OpenMeteoGeocodingResponse(List<Result> results) {

    public record Result(
            String name,
            double latitude,
            double longitude,
            String admin1,
            @JsonProperty("country_code") String countryCode) {
    }
}
