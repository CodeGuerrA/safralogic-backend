package com.safralogic.backend.modules.ndvi.domain.model;

/**
 * Números digitais crus do pixel do ponto numa cena (azul, vermelho, infravermelho próximo) e a classe da
 * camada de classificação da cena (SCL). Zero em todas as bandas é "sem dado".
 */
public record PixelReading(double blue, double red, double nir, int sceneClass) {
}
