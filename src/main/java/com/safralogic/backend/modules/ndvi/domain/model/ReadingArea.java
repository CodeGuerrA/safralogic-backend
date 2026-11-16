package com.safralogic.backend.modules.ndvi.domain.model;

/**
 * O quadrado que o satélite lê em volta do ponto do talhão.
 *
 * @param center     o ponto marcado no talhão
 * @param sideMeters lado do quadrado, em metros
 * @param south      limite sul, em graus de latitude
 * @param west       limite oeste, em graus de longitude
 * @param north      limite norte, em graus de latitude
 * @param east       limite leste, em graus de longitude
 */
public record ReadingArea(GeoPoint center, double sideMeters, double south, double west, double north,
        double east) {
}
