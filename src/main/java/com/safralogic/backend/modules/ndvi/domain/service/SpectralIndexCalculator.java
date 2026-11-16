package com.safralogic.backend.modules.ndvi.domain.service;

import java.util.Optional;
import java.util.Set;

import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;

/**
 * Converte o pixel cru da cena em NDVI, EVI e qualidade. Java puro.
 *
 * <p>Reflectância = (DN - deslocamento) / 10000. A partir do processamento 04.00 (25/01/2022) o Sentinel-2 L2A
 * grava a reflectância com deslocamento de 1000 (ESA, Level-2A Processing Overview); esquecer dele inclina o
 * NDVI para baixo (o mesmo pixel de soja daria 0,68 em vez de 0,90).
 *
 * <p>NDVI = (NIR - Red) / (NIR + Red). EVI = 2,5 (NIR - Red) / (NIR + 6 Red - 7,5 Blue + 1) (MODIS Vegetation
 * Index User's Guide, MOD13).
 *
 * <p>Qualidade pela camada de classificação da cena (SCL): 3 sombra de nuvem, 8 e 9 nuvem, 10 cirro e 11 neve
 * são CLOUDY; 0 sem dado, 1 saturado/defeituoso, 2 sombra de terreno e 7 não classificado são UNRELIABLE.
 */
public class SpectralIndexCalculator {

    private static final double QUANTIFICATION = 10_000.0;
    private static final double BOA_OFFSET = 1_000.0;
    private static final Set<Integer> CLOUDY_CLASSES = Set.of(3, 8, 9, 10, 11);
    private static final Set<Integer> CLEAR_CLASSES = Set.of(4, 5, 6);

    /** Vazio quando o pixel não tem dado (zero nas bandas) ou o denominador não existe. */
    public Optional<VegetationObservation> observe(SatelliteScene scene, PixelReading pixel) {
        if (pixel.red() <= 0 && pixel.nir() <= 0) {
            return Optional.empty();
        }
        double offset = hasBoaOffset(scene.processingBaseline()) ? BOA_OFFSET : 0.0;
        double red = (pixel.red() - offset) / QUANTIFICATION;
        double nir = (pixel.nir() - offset) / QUANTIFICATION;
        double blue = (pixel.blue() - offset) / QUANTIFICATION;

        double ndviDenominator = nir + red;
        double eviDenominator = nir + 6.0 * red - 7.5 * blue + 1.0;
        if (ndviDenominator <= 0 || eviDenominator == 0) {
            return Optional.empty();
        }
        double ndvi = clamp((nir - red) / ndviDenominator);
        double evi = clamp(2.5 * (nir - red) / eviDenominator);
        return Optional.of(new VegetationObservation(scene.date(), ndvi, evi, qualityOf(pixel.sceneClass()),
                scene.id()));
    }

    private static ObservationQuality qualityOf(int sceneClass) {
        if (CLEAR_CLASSES.contains(sceneClass)) {
            return ObservationQuality.CLEAR;
        }
        return CLOUDY_CLASSES.contains(sceneClass) ? ObservationQuality.CLOUDY : ObservationQuality.UNRELIABLE;
    }

    /** "05.12" e posteriores (>= 04.00) têm o deslocamento; versão ilegível é tratada como antiga. */
    static boolean hasBoaOffset(String baseline) {
        if (baseline == null) {
            return false;
        }
        try {
            return Double.parseDouble(baseline) >= 4.0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }
}
