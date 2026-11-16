package com.safralogic.backend.modules.ndvi.domain.model;

/** Média, em número digital cru, das bandas azul (B02), vermelho (B04) e infravermelho próximo (B08). */
public record BandMeans(double blue, double red, double nir) {
}
