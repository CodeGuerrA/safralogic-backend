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
        @Schema(description = "O quadrado que o satélite leu em volta do ponto do talhão; nulo quando não AVAILABLE", nullable = true) ReadingArea readingArea,
        @Schema(nullable = true) Period current,
        @Schema(description = "Safra anterior, para comparar; nula quando o talhão não tem", nullable = true) Period previous,
        Instant generatedAt) {

    @Schema(description = "Fonte do índice")
    public record Source(String name, @Schema(description = "Lado do pixel, em metros") int resolutionMeters) {
    }

    @Schema(description = "Quadrado lido em volta do ponto. O front só desenha: a conta é do servidor")
    public record ReadingArea(
            @Schema(description = "Lado do quadrado, em metros") double sideMeters,
            @Schema(description = "Limite sul, em graus de latitude") double south,
            @Schema(description = "Limite oeste, em graus de longitude") double west,
            @Schema(description = "Limite norte, em graus de latitude") double north,
            @Schema(description = "Limite leste, em graus de longitude") double east) {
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
            @Schema(description = "CLEAR (metade ou mais dos pixels sem nuvem), CLOUDY (menos da metade) ou UNRELIABLE (menos de 4 pixels com dado)") ObservationQuality quality,
            @Schema(description = "Quantos pixels de 10 m entraram na média") int pixels) {
    }

    public static VegetationSeriesResponse from(FieldVegetation vegetation) {
        return new VegetationSeriesResponse(vegetation.availability(), vegetation.reason(),
                new Source(vegetation.source().name(), vegetation.source().resolutionMeters()),
                readingArea(vegetation.readingArea()),
                period(vegetation.current()), period(vegetation.previous()), vegetation.generatedAt());
    }

    private static ReadingArea readingArea(com.safralogic.backend.modules.ndvi.domain.model.ReadingArea area) {
        if (area == null) {
            return null;
        }
        return new ReadingArea(area.sideMeters(), area.south(), area.west(), area.north(), area.east());
    }

    private static Period period(PeriodSeries series) {
        if (series == null) {
            return null;
        }
        return new Period(series.label(), series.start(), series.end(), series.partial(), series.scenesTotal(),
                series.scenesRead(), series.scenesFailed(), series.observations().stream().map(VegetationSeriesResponse::observation).toList());
    }

    private static Observation observation(VegetationObservation o) {
        return new Observation(o.date(), round(o.ndvi()), round(o.evi()), o.quality(), o.pixels());
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
