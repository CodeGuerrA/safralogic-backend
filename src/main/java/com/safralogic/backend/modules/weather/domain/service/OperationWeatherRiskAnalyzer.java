package com.safralogic.backend.modules.weather.domain.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;

/**
 * Regras agronômicas de risco climático por tipo de operação.
 *
 * Portadas de js/services/modules/weather-service.js, onde estavam corretas mas
 * sem teste e alimentadas por previsão simulada. Os limiares são os mesmos do
 * original — este serviço muda de onde vem o dado, não o que é considerado
 * arriscado.
 *
 * Adubação, calagem e "outro" não têm regra: também não tinham no original, e
 * inventar limiar para elas seria decidir agronomia sem respaldo.
 */
public class OperationWeatherRiskAnalyzer {

    /** Acima disso a deriva leva o produto para fora do alvo. */
    private static final double MAX_SPRAYING_WIND_KMH = 10.0;

    /** Abaixo disso a gota evapora antes de atingir a folha. */
    private static final double MIN_SPRAYING_HUMIDITY_PERCENT = 50.0;

    /** Qualquer chuva no dia já compromete aplicação e colheita. */
    private static final double RAIN_THRESHOLD_MM = 0.1;

    /** Volume que encharca o solo a ponto de atrapalhar o plantio. */
    private static final double HEAVY_RAIN_THRESHOLD_MM = 10.0;

    /** Mensagem sempre em pt-BR (vírgula decimal), seja qual for o locale da JVM: o app mostra e testa esse texto. */
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private static String format(String pattern, Object... args) {
        return String.format(PT_BR, pattern, args);
    }

    /** Falso para os tipos sem regra: o resultado vazio de {@link #analyze} não pode ser lido como "sem risco". */
    public boolean hasRule(OperationType type) {
        return switch (type) {
            case SPRAYING, HARVESTING, PLANTING -> true;
            case FERTILIZING, LIMING, OTHER -> false;
        };
    }

    /**
     * Variáveis que a regra do tipo usa e que o provedor não trouxe naquele dia. Com alguma faltando, a
     * regra não deve ser aplicada: dado ausente não é "vento 0 km/h" nem "umidade 0%".
     */
    public List<String> missingVariables(OperationType type, DailyForecast forecast) {
        List<String> missing = new ArrayList<>();
        switch (type) {
            case SPRAYING -> {
                if (forecast.maxWindSpeedKmh() == null) {
                    missing.add("vento");
                }
                if (forecast.precipitationMm() == null) {
                    missing.add("chuva");
                }
                if (forecast.meanHumidityPercent() == null) {
                    missing.add("umidade");
                }
            }
            case HARVESTING, PLANTING -> {
                if (forecast.precipitationMm() == null) {
                    missing.add("chuva");
                }
            }
            case FERTILIZING, LIMING, OTHER -> {
                // Sem regra, nada a exigir.
            }
        }
        return List.copyOf(missing);
    }

    /** Pressupõe que {@link #missingVariables} está vazio para o mesmo tipo e previsão. */
    public List<WeatherRisk> analyze(OperationType type, DailyForecast forecast) {
        List<WeatherRisk> risks = new ArrayList<>();
        boolean raining = forecast.precipitationMm() >= RAIN_THRESHOLD_MM;

        switch (type) {
            case SPRAYING -> {
                if (forecast.maxWindSpeedKmh() > MAX_SPRAYING_WIND_KMH) {
                    risks.add(WeatherRisk.high(
                            format("Vento de %.0f km/h inadequado (deriva).", forecast.maxWindSpeedKmh())));
                }
                if (raining) {
                    risks.add(WeatherRisk.high(
                            format("Chuva prevista de %.1f mm (lavagem do produto).", forecast.precipitationMm())));
                }
                if (forecast.meanHumidityPercent() < MIN_SPRAYING_HUMIDITY_PERCENT) {
                    risks.add(WeatherRisk.medium(
                            format("Umidade baixa (%.0f%%). Risco de evaporação.", forecast.meanHumidityPercent())));
                }
            }
            case HARVESTING -> {
                if (raining) {
                    risks.add(WeatherRisk.high(
                            format("Chuva prevista de %.1f mm impede a colheita (umidade do grão).", forecast.precipitationMm())));
                }
            }
            case PLANTING -> {
                if (forecast.precipitationMm() >= HEAVY_RAIN_THRESHOLD_MM) {
                    risks.add(WeatherRisk.medium(
                            format("Chuva forte de %.1f mm. Solo pode estar encharcado.", forecast.precipitationMm())));
                }
            }
            case FERTILIZING, LIMING, OTHER -> {
                // Sem regra definida — ver javadoc da classe.
            }
        }

        return List.copyOf(risks);
    }
}
