package com.safralogic.backend.modules.weather.domain.model;

/**
 * Coordenada geográfica de onde a previsão será consultada.
 *
 * Hoje é resolvida a partir da cidade/estado da fazenda. Quando o talhão passar
 * a ter geometria própria, basta trocar a origem — o restante do fluxo não muda.
 */
public record Coordinates(double latitude, double longitude) {
}
