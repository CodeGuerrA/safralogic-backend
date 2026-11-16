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
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

class WeatherModuleFacadeImplTest {

    private final AssessOperationWeatherService assess = mock(AssessOperationWeatherService.class);
    private final WeatherModuleFacadeImpl facade = new WeatherModuleFacadeImpl(assess, new OperationWeatherRiskAnalyzer());

    @Test
    void assessOperation_delegatesToTheAssessmentService() {
        LocalDate date = LocalDate.of(2026, 11, 18);
        OperationWeatherAssessment expected = OperationWeatherAssessment.assessed(List.of(), null);
        when(assess.execute(10L, OperationType.SPRAYING, date, "ana")).thenReturn(expected);

        assertThat(facade.assessOperation(10L, OperationType.SPRAYING, date, "ana")).isSameAs(expected);
        verify(assess).execute(10L, OperationType.SPRAYING, date, "ana");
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
