package com.safralogic.backend.modules.ndvi.domain.model;

import java.time.Instant;

import com.safralogic.backend.modules.ndvi.domain.enums.VegetationAvailability;

/**
 * Resposta do caso de uso. {@code readingArea}, {@code current} e {@code previous} só existem quando AVAILABLE; {@code reason} só
 * quando não.
 */
public record FieldVegetation(VegetationAvailability availability, String reason, VegetationSource source,
        ReadingArea readingArea, PeriodSeries current, PeriodSeries previous, Instant generatedAt) {

    public static FieldVegetation available(VegetationSource source, ReadingArea readingArea, PeriodSeries current, PeriodSeries previous,
            Instant now) {
        return new FieldVegetation(VegetationAvailability.AVAILABLE, null, source, readingArea, current, previous, now);
    }

    public static FieldVegetation unavailable(VegetationAvailability availability, String reason,
            VegetationSource source, Instant now) {
        return new FieldVegetation(availability, reason, source, null, null, null, now);
    }
}
