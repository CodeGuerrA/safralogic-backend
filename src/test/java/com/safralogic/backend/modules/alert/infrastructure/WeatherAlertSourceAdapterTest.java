package com.safralogic.backend.modules.alert.infrastructure;

import static com.safralogic.backend.modules.alert.AlertFixture.TODAY;
import static com.safralogic.backend.modules.alert.AlertFixture.operation;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.infrastructure.source.WeatherAlertSourceAdapter;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.service.AssessOperationWeatherService;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.model.WeatherRisk;

class WeatherAlertSourceAdapterTest {

    private final AssessOperationWeatherService assess = mock(AssessOperationWeatherService.class);
    private final WeatherAlertSourceAdapter adapter = new WeatherAlertSourceAdapter(assess);
    @Test
    void typeWithoutWeatherRule_isNotAssessed_andForecastIsNotConsulted() {
        WeatherCheck check = adapter.check(operation(1, OperationType.FERTILIZING, TODAY.plusDays(1)));

        assertThat(check.status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
        verify(assess, never()).execute(any(), any(), any(), any());
    }

    @Test
    void assessedWithHighRisk_becomesHighRisk_joiningTheMessages() {
        var op = operation(1, OperationType.SPRAYING, TODAY.plusDays(1));
        when(assess.execute(10L, OperationType.SPRAYING, op.date(), "ana")).thenReturn(
                OperationWeatherAssessment.assessed(List.of(WeatherRisk.medium("Umidade baixa."), WeatherRisk.high("Vento forte.")), null));

        WeatherCheck check = adapter.check(op);

        assertThat(check.status()).isEqualTo(WeatherCheck.Status.RISK);
        assertThat(check.finding().severity()).isEqualTo(AlertSeverity.HIGH);
        assertThat(check.finding().message()).isEqualTo("Umidade baixa. Vento forte.");
    }

    @Test
    void onlyMediumRisks_becomeMedium() {
        var op = operation(1, OperationType.PLANTING, TODAY.plusDays(1));
        when(assess.execute(any(), any(), any(), any())).thenReturn(
                OperationWeatherAssessment.assessed(List.of(WeatherRisk.medium("Chuva forte.")), null));

        assertThat(adapter.check(op).finding().severity()).isEqualTo(AlertSeverity.MEDIUM);
    }

    @Test
    void assessedWithoutRisks_isClear() {
        var op = operation(1, OperationType.HARVESTING, TODAY.plusDays(1));
        when(assess.execute(any(), any(), any(), any())).thenReturn(OperationWeatherAssessment.assessed(List.of(), null));

        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.CLEAR);
    }

    @Test
    void noForecastOrUnavailable_isNotAssessed_neverClear() {
        var op = operation(1, OperationType.HARVESTING, TODAY.plusDays(1));
        when(assess.execute(any(), any(), any(), any()))
                .thenReturn(OperationWeatherAssessment.noForecast("sem previsão"))
                .thenReturn(OperationWeatherAssessment.unavailable("fora do ar"));

        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
    }
}
