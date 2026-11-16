package com.safralogic.backend.modules.weather.api.dto.response;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.ForecastAvailability;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;

class OperationWeatherResponseTest {

    private static final DailyForecast DAY =
            new DailyForecast(LocalDate.of(2026, 11, 20), 5.0, 0.0, 10, 60.0, 30.0, 18.0);

    @Test
    @DisplayName("Tipo sem regra: contrato diz rulesApplied=false e safe=false")
    void withoutRule_isNotSafe() {
        OperationWeatherResponse response =
                OperationWeatherResponse.from(OperationWeatherAssessment.assessedWithoutRule(DAY));

        assertEquals(ForecastAvailability.AVAILABLE, response.availability());
        assertFalse(response.rulesApplied());
        assertFalse(response.safe());
        assertTrue(response.risks().isEmpty());
    }

    @Test
    @DisplayName("Regra aplicada e sem risco: safe=true e rulesApplied=true")
    void withRuleAndNoRisk_isSafe() {
        OperationWeatherResponse response =
                OperationWeatherResponse.from(OperationWeatherAssessment.assessed(List.of(), DAY));

        assertTrue(response.rulesApplied());
        assertTrue(response.safe());
    }
}
