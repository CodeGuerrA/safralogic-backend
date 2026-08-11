package com.safralogic.backend.modules.weather.domain.model;

/**
 * Por que existe: "não sei" NUNCA pode ser exibido como "sem risco".
 *
 * Se a ausência de alerta significasse indistintamente "tempo bom" e "não
 * consegui consultar", o agrônomo passaria a ler silêncio como aprovação — e o
 * sistema ficaria pior do que quando não avisava nada.
 */
public enum ForecastAvailability {
    /** Há previsão para a data e ela foi avaliada. */
    AVAILABLE,
    /** Data fora da janela de previsão (passado ou além do horizonte do provedor). */
    NO_FORECAST,
    /** Provedor indisponível, cidade não localizada ou falha de rede. */
    UNAVAILABLE
}
