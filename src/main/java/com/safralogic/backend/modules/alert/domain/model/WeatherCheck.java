package com.safralogic.backend.modules.alert.domain.model;

/**
 * O resultado de olhar o clima de uma operação. {@code NOT_ASSESSED} (tipo sem regra, fazenda sem
 * localização, sem previsão, provedor fora do ar) nunca vale como "sem risco": quem consome só pode
 * resolver um aviso com {@code CLEAR}, e só cria aviso com {@code RISK}.
 */
public record WeatherCheck(Status status, WeatherFinding finding) {

    public enum Status { RISK, CLEAR, NOT_ASSESSED }

    private static final WeatherCheck CLEAR = new WeatherCheck(Status.CLEAR, null);
    private static final WeatherCheck NOT_ASSESSED = new WeatherCheck(Status.NOT_ASSESSED, null);

    public static WeatherCheck risk(WeatherFinding finding) {
        return new WeatherCheck(Status.RISK, finding);
    }

    public static WeatherCheck clear() {
        return CLEAR;
    }

    public static WeatherCheck notAssessed() {
        return NOT_ASSESSED;
    }
}
