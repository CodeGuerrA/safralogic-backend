package com.safralogic.backend.modules.weather.domain.dto;

import java.time.Instant;
import java.util.List;

/** Previsão de vários dias de uma fazenda; lista vazia só significa "sem dias" com a disponibilidade dizendo o porquê. */
public record FarmForecastView(
        WeatherAvailability availability,
        Instant fetchedAt,
        List<DailyForecastView> days,
        String reason) {
}
