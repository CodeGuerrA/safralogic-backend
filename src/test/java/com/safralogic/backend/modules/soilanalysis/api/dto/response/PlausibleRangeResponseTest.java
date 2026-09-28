package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;
import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;

/**
 * Os limites saem como texto simples: o navegador mostra "400" ao lado do campo,
 * nunca "4.0E+2" nem um número que o JSON.parse arredondou.
 */
class PlausibleRangeResponseTest {

    @Test
    void from_writesTheLimitsAsPlainText() {
        PlausibleRangeResponse response = PlausibleRangeResponse.from(
                new ReportedRange(PlausibleRange.CALCIUM, BigDecimal.ZERO, new BigDecimal("4.0E+2")));

        assertThat(response.attribute()).isEqualTo("CALCIUM");
        assertThat(response.minimum()).isEqualTo("0");
        assertThat(response.maximum()).isEqualTo("400");
    }

    @Test
    void from_keepsTheDecimalsOfTheTable() {
        PlausibleRangeResponse response = PlausibleRangeResponse.from(
                new ReportedRange(PlausibleRange.SMP_INDEX, new BigDecimal("3.0"), new BigDecimal("7.5")));

        assertThat(response.minimum()).isEqualTo("3.0");
        assertThat(response.maximum()).isEqualTo("7.5");
    }
}
