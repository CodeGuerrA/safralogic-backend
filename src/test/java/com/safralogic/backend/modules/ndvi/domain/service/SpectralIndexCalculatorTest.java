package com.safralogic.backend.modules.ndvi.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;

class SpectralIndexCalculatorTest {

    private final SpectralIndexCalculator calculator = new SpectralIndexCalculator();

    private static SatelliteScene scene(String baseline) {
        return new SatelliteScene("S2B_x", LocalDate.of(2026, 5, 5), baseline);
    }

    // Pixel real de lavoura (Sentinel-2, 05/05/2026): B02=1329, B04=1282, B08=6933, SCL=4.
    private static final PixelReading CROP = new PixelReading(1329, 1282, 6933, 4);

    @Test
    void baseline04OrNewer_removesTheThousandOffset() {
        VegetationObservation o = calculator.observe(scene("05.12"), CROP).orElseThrow();

        // red = 0,0282, nir = 0,5933 -> NDVI 0,909. Sem o deslocamento daria 0,688.
        assertThat(o.ndvi()).isCloseTo(0.909, within(0.001));
        assertThat(o.evi()).isCloseTo(0.932, within(0.001));
        assertThat(o.quality()).isEqualTo(ObservationQuality.CLEAR);
    }

    @Test
    void olderBaseline_hasNoOffset() {
        VegetationObservation o = calculator.observe(scene("03.00"), CROP).orElseThrow();

        assertThat(o.ndvi()).isCloseTo(0.688, within(0.001));
    }

    @Test
    void sceneClassDecidesTheQuality() {
        assertThat(qualityOf(4)).isEqualTo(ObservationQuality.CLEAR);
        assertThat(qualityOf(5)).isEqualTo(ObservationQuality.CLEAR);
        for (int cloudy : new int[] { 3, 8, 9, 10, 11 }) {
            assertThat(qualityOf(cloudy)).isEqualTo(ObservationQuality.CLOUDY);
        }
        for (int doubtful : new int[] { 1, 2, 7 }) {
            assertThat(qualityOf(doubtful)).isEqualTo(ObservationQuality.UNRELIABLE);
        }
    }

    @Test
    void pixelWithoutData_givesNoObservation() {
        assertThat(calculator.observe(scene("05.12"), new PixelReading(0, 0, 0, 0))).isEmpty();
    }

    @Test
    void valuesStayBetweenMinusOneAndOne() {
        VegetationObservation o = calculator.observe(scene("05.12"), new PixelReading(1000, 1001, 9000, 4))
                .orElseThrow();

        assertThat(o.ndvi()).isBetween(-1.0, 1.0);
        assertThat(o.evi()).isBetween(-1.0, 1.0);
    }

    private ObservationQuality qualityOf(int sceneClass) {
        return calculator.observe(scene("05.12"), new PixelReading(1329, 1282, 6933, sceneClass)).orElseThrow()
                .quality();
    }
}
