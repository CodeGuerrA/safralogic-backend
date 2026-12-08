package com.safralogic.backend.modules.ai.infrastructure.agent.tools.weather;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.dto.DailyForecastView;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;
import com.safralogic.backend.modules.weather.domain.dto.WeatherAvailability;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskLevel;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskView;

/**
 * O texto do clima que vai direto ao usuário. A regra que o protege: sem previsão, sem regra para o tipo ou com a
 * consulta fora do ar, o texto NUNCA diz que não há risco, porque silêncio não é aprovação.
 */
final class WeatherReplyFormatter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int FORECAST_DAYS_SHOWN = 7;

    private WeatherReplyFormatter() {
    }

    static String risk(OperationWeatherView assessment, OperationType type, String fieldName, LocalDate date) {
        String what = type.getDescription() + " " + NameRefs.named("no talhão", SeasonResultFormatter.plain(fieldName))
                + " em "
                + date.format(DAY);
        return switch (assessment.availability()) {
            case NO_FORECAST, UNAVAILABLE -> "Não foi possível avaliar o clima para " + what + ". "
                    + SeasonResultFormatter.plain(assessment.reason())
                    + " Isso não significa que a operação é segura: sem previsão, não há avaliação.";
            case AVAILABLE -> available(assessment, type, what);
        };
    }

    private static String available(OperationWeatherView assessment, OperationType type, String what) {
        String forecast = forecastLine(assessment.forecast());
        if (!assessment.rulesApplied()) {
            return "Não há regra de clima para " + type.getDescription() + ": o risco não foi avaliado para " + what
                    + ". " + forecast;
        }
        if (assessment.risks().isEmpty()) {
            return "Nenhum risco climático identificado para " + what + ". " + forecast;
        }
        StringBuilder text = new StringBuilder("Riscos climáticos para " + what + ":\n\n");
        for (WeatherRiskView risk : assessment.risks()) {
            text.append("- **").append(risk.level() == WeatherRiskLevel.HIGH ? "Alto" : "Médio").append(":** ")
                    .append(SeasonResultFormatter.plain(risk.message())).append('\n');
        }
        return text.append('\n').append(forecast).toString();
    }

    static String forecast(FarmForecastView forecast, String farmName) {
        String farm = SeasonResultFormatter.plain(farmName);
        if (forecast.availability() != WeatherAvailability.AVAILABLE || forecast.days().isEmpty()) {
            return "Previsão indisponível para " + NameRefs.named("a fazenda", farm) + ". "
                    + SeasonResultFormatter.plain(forecast.reason());
        }
        StringBuilder text = new StringBuilder("Previsão " + NameRefs.named("da fazenda", farm)
                + " para os próximos dias:\n\n"
                + "| Data | Mín / Máx (°C) | Chuva (mm) | Chance de chuva | Vento máx (km/h) |\n"
                + "|---|---|---|---|---|\n");
        for (DailyForecastView day : forecast.days().stream().limit(FORECAST_DAYS_SHOWN).toList()) {
            text.append("| ").append(day.date().format(DAY)).append(" | ")
                    .append(number(day.minTemperatureCelsius())).append(" / ").append(number(day.maxTemperatureCelsius()))
                    .append(" | ").append(number(day.precipitationMm())).append(" | ")
                    .append(day.precipitationProbabilityPercent() == null ? "—" : day.precipitationProbabilityPercent() + "%")
                    .append(" | ").append(number(day.maxWindSpeedKmh())).append(" |\n");
        }
        return text.toString();
    }

    private static String forecastLine(DailyForecastView day) {
        if (day == null) {
            return "";
        }
        return "Previsão do dia: vento máx " + number(day.maxWindSpeedKmh()) + " km/h, chuva " + number(day.precipitationMm())
                + " mm, umidade " + number(day.meanHumidityPercent()) + "%.";
    }

    /** Número com vírgula decimal; ausente é "—", nunca zero. */
    private static String number(Double value) {
        return value == null ? "—" : Edits.decimal(java.math.BigDecimal.valueOf(value).setScale(1, java.math.RoundingMode.HALF_EVEN));
    }
}
