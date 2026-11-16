package com.safralogic.backend.modules.ndvi.domain.model;

/**
 * De onde vem o índice e com que resolução.
 *
 * @param name             nome da fonte
 * @param resolutionMeters lado do pixel, em metros
 */
public record VegetationSource(String name, int resolutionMeters) {
}
