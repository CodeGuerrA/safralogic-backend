package com.safralogic.backend.modules.weather.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
import com.safralogic.backend.modules.weather.application.service.GetFarmForecastService;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;
import com.safralogic.backend.modules.weather.domain.dto.WeatherAvailability;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskLevel;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskView;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.FarmForecast;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

class WeatherModuleFacadeImplTest {

    private final AssessOperationWeatherService assess = mock(AssessOperationWeatherService.class);
    private final GetFarmForecastService forecast = mock(GetFarmForecastService.class);
    private final WeatherModuleFacadeImpl facade = new WeatherModuleFacadeImpl(assess, forecast,
            new OperationWeatherRiskAnalyzer());

    @Test
    void assessOperation_delegatesToTheService_andReturnsOnlyTheDto() {
        LocalDate date = LocalDate.of(2026, 11, 18);
        DailyForecast day = new DailyForecast(date, 28.0, 1.2, 40, 70.0, 31.0, 19.0);
        when(assess.execute(10L, OperationType.SPRAYING, date, "ana")).thenReturn(
                OperationWeatherAssessment.assessed(List.of(WeatherRisk.high("Vento forte.")), day));

        OperationWeatherView view = facade.assessOperation(10L, OperationType.SPRAYING, date, "ana");

        verify(assess).execute(10L, OperationType.SPRAYING, date, "ana");
        assertThat(view.availability()).isEqualTo(WeatherAvailability.AVAILABLE);
        assertThat(view.rulesApplied()).isTrue();
        assertThat(view.risks()).containsExactly(new WeatherRiskView(WeatherRiskLevel.HIGH, "Vento forte."));
        assertThat(view.forecast().maxWindSpeedKmh()).isEqualTo(28.0);
        assertThat(view.forecast().date()).isEqualTo(date);
        assertThat(view.isSafe()).isFalse();
    }

    @Test
    void assessOperation_withoutForecastOrRule_neverReadsAsSafe() {
        LocalDate date = LocalDate.of(2026, 11, 18);
        when(assess.execute(10L, OperationType.LIMING, date, "ana"))
                .thenReturn(OperationWeatherAssessment.assessedWithoutRule(null))
                .thenReturn(OperationWeatherAssessment.noForecast("sem previsão"));

        assertThat(facade.assessOperation(10L, OperationType.LIMING, date, "ana").isSafe()).isFalse();
        OperationWeatherView none = facade.assessOperation(10L, OperationType.LIMING, date, "ana");
        assertThat(none.isSafe()).isFalse();
        assertThat(none.forecast()).isNull();
        assertThat(none.reason()).isEqualTo("sem previsão");
    }

    @Test
    void farmForecast_delegatesToTheForecastService_whichChecksTheOwner() {
        when(forecast.execute(4L, "ana")).thenReturn(FarmForecast.unavailable(java.time.Instant.EPOCH, "sem previsão"));

        FarmForecastView view = facade.farmForecast(4L, "ana");

        assertThat(view.availability()).isEqualTo(WeatherAvailability.UNAVAILABLE);
        assertThat(view.reason()).isEqualTo("sem previsão");
        assertThat(view.days()).isEmpty();
    }

    @Test
    void hasRule_followsTheAnalyzer_soTheRuleTableHasASingleSource() {
        assertThat(facade.hasRule(OperationType.SPRAYING)).isTrue();
        assertThat(facade.hasRule(OperationType.HARVESTING)).isTrue();
        assertThat(facade.hasRule(OperationType.PLANTING)).isTrue();
        assertThat(facade.hasRule(OperationType.FERTILIZING)).isFalse();
        assertThat(facade.hasRule(OperationType.LIMING)).isFalse();
        assertThat(facade.hasRule(OperationType.OTHER)).isFalse();
    }
}
