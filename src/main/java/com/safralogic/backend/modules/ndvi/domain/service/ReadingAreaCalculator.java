package com.safralogic.backend.modules.ndvi.domain.service;

import java.math.BigDecimal;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;

/**
 * Monta o quadrado de leitura em volta do ponto do talhão. Java puro.
 *
 * <p>Um pixel do Sentinel-2 tem 10 m: ler um só pixel no ponto dá um valor ruidoso e basta a marcação cair numa
 * estrada ou na borda para o vigor sair errado. O quadrado tem 50 m de lado (25 pixels de 10 m), e o satélite
 * devolve a média dos pixels dentro dele. Talhão pequeno encolhe o quadrado para não sair da lavoura: o lado
 * é a metade do lado de um quadrado com a área do talhão, nunca abaixo de 20 m (dois pixels) e nunca acima de
 * 50 m. Talhão sem área informada usa os 50 m. O lado sai em metros inteiros.
 *
 * <p>Grau de latitude = 111.320 m (aproximação esférica, boa para um quadrado de dezenas de metros); o de
 * longitude encolhe com o cosseno da latitude.
 */
public class ReadingAreaCalculator {

    static final double MAX_SIDE_METERS = 50.0;
    static final double MIN_SIDE_METERS = 20.0;
    private static final double METERS_PER_DEGREE_OF_LATITUDE = 111_320.0;
    private static final double SQUARE_METERS_PER_HECTARE = 10_000.0;

    /** @param areaHectares área do talhão, ou nula quando não foi informada */
    public ReadingArea around(GeoPoint point, BigDecimal areaHectares) {
        double side = sideFor(areaHectares);
        double halfLatitude = (side / 2.0) / METERS_PER_DEGREE_OF_LATITUDE;
        double halfLongitude = halfLatitude / Math.cos(Math.toRadians(point.latitude()));
        return new ReadingArea(point, side, point.latitude() - halfLatitude, point.longitude() - halfLongitude,
                point.latitude() + halfLatitude, point.longitude() + halfLongitude);
    }

    private static double sideFor(BigDecimal areaHectares) {
        if (areaHectares == null || areaHectares.signum() <= 0) {
            return MAX_SIDE_METERS;
        }
        double equivalentSide = Math.sqrt(areaHectares.doubleValue() * SQUARE_METERS_PER_HECTARE);
        double side = Math.min(MAX_SIDE_METERS, equivalentSide / 2.0);
        return Math.max(MIN_SIDE_METERS, Math.round(side));
    }
}
