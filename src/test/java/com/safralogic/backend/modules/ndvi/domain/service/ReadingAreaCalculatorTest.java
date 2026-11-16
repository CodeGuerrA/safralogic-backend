package com.safralogic.backend.modules.ndvi.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;

class ReadingAreaCalculatorTest {

    private final ReadingAreaCalculator calculator = new ReadingAreaCalculator();

    @Test
    void bigField_readsASquareOfFiftyMetersAroundThePoint() {
        // Ponto genérico (-23,3 / -51,0): a conta de referência medida ao vivo no Planetary Computer.
        ReadingArea area = calculator.around(new GeoPoint(-23.3, -51.0), new BigDecimal("120.5"));

        assertThat(area.sideMeters()).isEqualTo(50.0);
        assertThat(area.center()).isEqualTo(new GeoPoint(-23.3, -51.0));
        // 25 m para cada lado: 25 / 111.320 = 0,000224577 grau de latitude
        assertThat(area.north() - area.south()).isCloseTo(2 * 0.00022457779375, within(1e-9));
        assertThat((area.north() + area.south()) / 2).isCloseTo(-23.3, within(1e-9));
        // a longitude é escalada por cos(latitude): 0,000224577 / cos(23,3) = 0,000244519
        assertThat(area.east() - area.west()).isCloseTo(2 * 0.000244519221056, within(1e-9));
        assertThat((area.east() + area.west()) / 2).isCloseTo(-51.0, within(1e-9));
    }

    @Test
    void smallField_shrinksTheSquareToHalfOfItsEquivalentSide() {
        // 0,5 ha = 5.000 m2, lado equivalente 70,7 m, metade = 35,4 m -> 35 m
        ReadingArea area = calculator.around(new GeoPoint(-23.3, -51.0), new BigDecimal("0.5"));

        assertThat(area.sideMeters()).isEqualTo(35.0);
    }

    @Test
    void fieldWithoutArea_usesFiftyMeters() {
        assertThat(calculator.around(new GeoPoint(-23.3, -51.0), null).sideMeters()).isEqualTo(50.0);
        assertThat(calculator.around(new GeoPoint(-23.3, -51.0), BigDecimal.ZERO).sideMeters()).isEqualTo(50.0);
    }

    @Test
    void tinyField_neverGoesBelowTwentyMeters() {
        // 0,1 ha: metade do lado equivalente seria 15,8 m
        assertThat(calculator.around(new GeoPoint(-23.3, -51.0), new BigDecimal("0.1")).sideMeters())
                .isEqualTo(20.0);
    }

    @Test
    void nearTheEquator_longitudeDegreesMatchLatitudeDegrees() {
        ReadingArea area = calculator.around(new GeoPoint(0.0, -51.0), new BigDecimal("120"));

        assertThat(area.east() - area.west()).isCloseTo(area.north() - area.south(), within(1e-9));
    }

    @Test
    void thePointIsAlwaysInsideTheSquare() {
        ReadingArea area = calculator.around(new GeoPoint(-13.452134, -56.089201), new BigDecimal("30"));

        assertThat(area.south()).isLessThan(-13.452134);
        assertThat(area.north()).isGreaterThan(-13.452134);
        assertThat(area.west()).isLessThan(-56.089201);
        assertThat(area.east()).isGreaterThan(-56.089201);
    }
}
