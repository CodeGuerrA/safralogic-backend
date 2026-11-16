package com.safralogic.backend.modules.ndvi.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.BandMeans;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;

class SpectralIndexCalculatorTest {

    private final SpectralIndexCalculator calculator = new SpectralIndexCalculator();

    private static SatelliteScene scene(String baseline) {
        return new SatelliteScene("S2B_x", LocalDate.of(2026, 5, 5), baseline);
    }

    // Médias de lavoura (Sentinel-2, 05/05/2026): B02=1329, B04=1282, B08=6933.
    private static final BandMeans CROP = new BandMeans(1329, 1282, 6933);
    // Nuvem fina: mais claro no vermelho e no azul, infravermelho menor.
    private static final BandMeans HAZE = new BandMeans(2500, 2400, 4000);

    private static AreaReading reading(int clearPixels, int validPixels) {
        return new AreaReading(CROP, HAZE, clearPixels, validPixels);
    }

    @Test
    void baseline04OrNewer_removesTheThousandOffset() {
        VegetationObservation o = calculator.observe(scene("05.12"), reading(25, 25)).orElseThrow();

        // red = 0,0282, nir = 0,5933 -> NDVI 0,909. Sem o deslocamento daria 0,688.
        assertThat(o.ndvi()).isCloseTo(0.909, within(0.001));
        assertThat(o.evi()).isCloseTo(0.932, within(0.001));
        assertThat(o.quality()).isEqualTo(ObservationQuality.CLEAR);
    }

    @Test
    void olderBaseline_hasNoOffset() {
        VegetationObservation o = calculator.observe(scene("03.00"), reading(25, 25)).orElseThrow();

        assertThat(o.ndvi()).isCloseTo(0.688, within(0.001));
    }

    @Test
    void moreThanHalfOfThePixelsClear_isClearAndUsesTheClearMeans() {
        VegetationObservation o = calculator.observe(scene("05.12"), reading(32, 42)).orElseThrow();

        assertThat(o.quality()).isEqualTo(ObservationQuality.CLEAR);
        assertThat(o.ndvi()).isCloseTo(0.909, within(0.001));
        assertThat(o.pixels()).isEqualTo(32);
    }

    @Test
    void exactlyHalfClear_stillCountsAsClear() {
        VegetationObservation o = calculator.observe(scene("05.12"), reading(10, 20)).orElseThrow();

        assertThat(o.quality()).isEqualTo(ObservationQuality.CLEAR);
    }

    @Test
    void lessThanHalfClear_isCloudyAndUsesTheMeansOfAllPixels() {
        VegetationObservation o = calculator.observe(scene("05.12"), reading(9, 20)).orElseThrow();

        assertThat(o.quality()).isEqualTo(ObservationQuality.CLOUDY);
        // red = (2400-1000)/10000 = 0,14; nir = 0,30 -> NDVI 0,364 (e não 0,909 dos pixels limpos)
        assertThat(o.ndvi()).isCloseTo(0.364, within(0.001));
        assertThat(o.pixels()).isEqualTo(20);
    }

    @Test
    void noClearPixelAtAll_isCloudy() {
        VegetationObservation o = calculator.observe(scene("05.12"), reading(0, 30)).orElseThrow();

        assertThat(o.quality()).isEqualTo(ObservationQuality.CLOUDY);
    }

    @Test
    void fewerThanFourValidPixels_isUnreliableEvenIfAllAreClear() {
        VegetationObservation o = calculator.observe(scene("05.12"), reading(3, 3)).orElseThrow();

        assertThat(o.quality()).isEqualTo(ObservationQuality.UNRELIABLE);
        assertThat(o.pixels()).isEqualTo(3);
    }

    @Test
    void fourValidPixels_areEnoughToBeRead() {
        assertThat(calculator.observe(scene("05.12"), reading(4, 4)).orElseThrow().quality())
                .isEqualTo(ObservationQuality.CLEAR);
    }

    @Test
    void noValidPixel_givesNoObservation() {
        assertThat(calculator.observe(scene("05.12"), new AreaReading(new BandMeans(0, 0, 0),
                new BandMeans(0, 0, 0), 0, 0))).isEmpty();
    }

    @Test
    void valuesStayBetweenMinusOneAndOne() {
        AreaReading extreme = new AreaReading(new BandMeans(1000, 1001, 9000), new BandMeans(1000, 1001, 9000), 9, 9);
        VegetationObservation o = calculator.observe(scene("05.12"), extreme).orElseThrow();

        assertThat(o.ndvi()).isBetween(-1.0, 1.0);
        assertThat(o.evi()).isBetween(-1.0, 1.0);
    }
}
