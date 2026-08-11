package com.safralogic.backend.modules.weather.domain.model;

/**
 * Um risco identificado, com a mensagem que o agrônomo lê na tela.
 */
public record WeatherRisk(RiskLevel level, String message) {

    public static WeatherRisk high(String message) {
        return new WeatherRisk(RiskLevel.HIGH, message);
    }

    public static WeatherRisk medium(String message) {
        return new WeatherRisk(RiskLevel.MEDIUM, message);
    }
}
