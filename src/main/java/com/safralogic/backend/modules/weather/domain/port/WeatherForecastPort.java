package com.safralogic.backend.modules.weather.domain.port;

import java.time.LocalDate;
import java.util.Optional;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;

/**
 * Contrato do domínio para obter previsão do tempo.
 *
 * Existe para que a troca de fornecedor (Open-Meteo, OpenWeather, ClimAPI da
 * Embrapa) seja a substituição de um adapter, sem tocar na regra agronômica.
 * Isso importa porque o plano gratuito do Open-Meteo é de uso não-comercial:
 * quando o produto for vendido, a migração precisa custar uma classe.
 */
public interface WeatherForecastPort {

    /**
     * @return a previsão do dia, ou vazio quando a data está fora da janela
     *         coberta pelo provedor.
     */
    Optional<DailyForecast> findDailyForecast(Coordinates coordinates, LocalDate date);
}
