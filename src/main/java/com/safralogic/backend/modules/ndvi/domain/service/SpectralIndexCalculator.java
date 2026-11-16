package com.safralogic.backend.modules.ndvi.domain.service;

import java.util.Optional;

import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.BandMeans;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;

/**
 * Converte a leitura do quadrado em NDVI, EVI e qualidade. Java puro.
 *
 * <p>Reflectância = (DN - deslocamento) / 10000. A partir do processamento 04.00 (25/01/2022) o Sentinel-2 L2A
 * grava a reflectância com deslocamento de 1000 (ESA, Level-2A Processing Overview); esquecer dele inclina o
 * NDVI para baixo (o mesmo pixel de soja daria 0,68 em vez de 0,90). O deslocamento é linear, então vale
 * para a média dos pixels do mesmo jeito que para um pixel.
 *
 * <p>NDVI = (NIR - Red) / (NIR + Red). EVI = 2,5 (NIR - Red) / (NIR + 6 Red - 7,5 Blue + 1) (MODIS Vegetation
 * Index User's Guide, MOD13).
 *
 * <p>Qualidade pela fração de pixels sem nuvem (classes SCL 4, 5 e 6) entre os pixels com dado, o critério de
 * "mais da metade dos pixels bons" do Digital Earth Africa (Crop health): CLEAR quando a fração é de 50% ou
 * mais, e o índice sai da média dos pixels limpos; senão CLOUDY, com a média de todos. Com menos de
 * {@value #MIN_PIXELS} pixels com dado a média não é confiável (UNRELIABLE).
 */
public class SpectralIndexCalculator {

    private static final double QUANTIFICATION = 10_000.0;
    private static final double BOA_OFFSET = 1_000.0;
    private static final int MIN_PIXELS = 4;
    private static final double MIN_CLEAR_FRACTION = 0.5;

    /** Vazio quando não há pixel com dado, a média é zero nas bandas ou o denominador não existe. */
    public Optional<VegetationObservation> observe(SatelliteScene scene, AreaReading reading) {
        if (reading.validPixels() <= 0) {
            return Optional.empty();
        }
        boolean clear = reading.validPixels() >= MIN_PIXELS
                && (double) reading.clearPixels() / reading.validPixels() >= MIN_CLEAR_FRACTION;
        BandMeans means = clear ? reading.clear() : reading.all();
        if (means.red() <= 0 && means.nir() <= 0) {
            return Optional.empty();
        }
        double offset = hasBoaOffset(scene.processingBaseline()) ? BOA_OFFSET : 0.0;
        double red = (means.red() - offset) / QUANTIFICATION;
        double nir = (means.nir() - offset) / QUANTIFICATION;
        double blue = (means.blue() - offset) / QUANTIFICATION;

        double ndviDenominator = nir + red;
        double eviDenominator = nir + 6.0 * red - 7.5 * blue + 1.0;
        if (ndviDenominator <= 0 || eviDenominator == 0) {
            return Optional.empty();
        }
        double ndvi = clamp((nir - red) / ndviDenominator);
        double evi = clamp(2.5 * (nir - red) / eviDenominator);
        return Optional.of(new VegetationObservation(scene.date(), ndvi, evi, qualityOf(reading, clear), scene.id(),
                clear ? reading.clearPixels() : reading.validPixels()));
    }

    private static ObservationQuality qualityOf(AreaReading reading, boolean clear) {
        if (reading.validPixels() < MIN_PIXELS) {
            return ObservationQuality.UNRELIABLE;
        }
        return clear ? ObservationQuality.CLEAR : ObservationQuality.CLOUDY;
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
