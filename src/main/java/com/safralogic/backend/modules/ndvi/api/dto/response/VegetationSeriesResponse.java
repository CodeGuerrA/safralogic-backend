package com.safralogic.backend.modules.ndvi.api.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.enums.VegetationAvailability;
import com.safralogic.backend.modules.ndvi.domain.model.FieldVegetation;
import com.safralogic.backend.modules.ndvi.domain.model.PeriodSeries;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Série de vigor (NDVI e EVI) do talhão na safra atual e na anterior")
public record VegetationSeriesResponse(
        @Schema(description = "AVAILABLE, DISABLED (função desligada), NO_LOCATION (talhão sem ponto) ou UNAVAILABLE (provedor falhou ou limitou)") VegetationAvailability availability,
        @Schema(description = "Explicação quando não AVAILABLE", nullable = true) String reason,
        Source source,
        @Schema(nullable = true) Period current,
        @Schema(description = "Safra anterior, para comparar; nula quando o talhão não tem", nullable = true) Period previous,
        Instant generatedAt) {

    @Schema(description = "Fonte do índice")
    public record Source(String name, @Schema(description = "Lado do pixel, em metros") int resolutionMeters) {
    }

    public record Period(
            String label,
            LocalDate start,
            LocalDate end,
            @Schema(description = "true enquanto parte das imagens ainda está sendo lida: pergunte de novo em alguns segundos") boolean partial,
            int scenesTotal,
            int scenesRead,
            @Schema(description = "imagens que o provedor recusou ou não conseguiu entregar; não melhoram perguntando de novo na hora") int scenesFailed,
            List<Observation> observations) {
    }

    public record Observation(
            LocalDate date,
            @Schema(description = "NDVI, de -1 a 1") double ndvi,
            @Schema(description = "EVI, de -1 a 1") double evi,
            @Schema(description = "CLEAR, CLOUDY (nuvem ou sombra) ou UNRELIABLE (dado duvidoso)") ObservationQuality quality) {
    }

    public static VegetationSeriesResponse from(FieldVegetation vegetation) {
        return new VegetationSeriesResponse(vegetation.availability(), vegetation.reason(),
                new Source(vegetation.source().name(), vegetation.source().resolutionMeters()),
                period(vegetation.current()), period(vegetation.previous()), vegetation.generatedAt());
    }

    private static Period period(PeriodSeries series) {
        if (series == null) {
            return null;
        }
        return new Period(series.label(), series.start(), series.end(), series.partial(), series.scenesTotal(),
                series.scenesRead(), series.scenesFailed(), series.observations().stream().map(VegetationSeriesResponse::observation).toList());
    }

    private static Observation observation(VegetationObservation o) {
        return new Observation(o.date(), round(o.ndvi()), round(o.evi()), o.quality());
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
