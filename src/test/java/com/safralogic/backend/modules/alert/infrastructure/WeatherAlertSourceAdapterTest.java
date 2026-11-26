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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.infrastructure.source.WeatherAlertSourceAdapter;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.facade.WeatherModuleFacade;
import com.safralogic.backend.modules.weather.domain.dto.DailyForecastView;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;
import com.safralogic.backend.modules.weather.domain.dto.WeatherAvailability;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskLevel;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskView;

class WeatherAlertSourceAdapterTest {

    private final WeatherModuleFacade assess = mock(WeatherModuleFacade.class);
    private final WeatherAlertSourceAdapter adapter = new WeatherAlertSourceAdapter(assess);

    @BeforeEach
    void setUp() {
        // mesma tabela do OperationWeatherRiskAnalyzer.hasRule: pulverização, colheita e plantio têm regra
        when(assess.hasRule(any())).thenAnswer(i -> switch ((OperationType) i.getArgument(0)) {
            case SPRAYING, HARVESTING, PLANTING -> true;
            default -> false;
        });
    }


    @Test
    void typeWithoutWeatherRule_isNotAssessed_andForecastIsNotConsulted() {
        WeatherCheck check = adapter.check(operation(1, OperationType.FERTILIZING, TODAY.plusDays(1)));

        assertThat(check.status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
        verify(assess, never()).assessOperation(any(), any(), any(), any());
    }

    @Test
    void assessedWithHighRisk_becomesHighRisk_joiningTheMessages() {
        var op = operation(1, OperationType.SPRAYING, TODAY.plusDays(1));
        when(assess.assessOperation(10L, OperationType.SPRAYING, op.date(), "ana")).thenReturn(
                assessed(List.of(new WeatherRiskView(WeatherRiskLevel.MEDIUM, "Umidade baixa."), new WeatherRiskView(WeatherRiskLevel.HIGH, "Vento forte.")), null));

        WeatherCheck check = adapter.check(op);

        assertThat(check.status()).isEqualTo(WeatherCheck.Status.RISK);
        assertThat(check.finding().severity()).isEqualTo(AlertSeverity.HIGH);
        assertThat(check.finding().message()).isEqualTo("Umidade baixa. Vento forte.");
    }

    @Test
    void onlyMediumRisks_becomeMedium() {
        var op = operation(1, OperationType.PLANTING, TODAY.plusDays(1));
        when(assess.assessOperation(any(), any(), any(), any())).thenReturn(
                assessed(List.of(new WeatherRiskView(WeatherRiskLevel.MEDIUM, "Chuva forte.")), null));

        assertThat(adapter.check(op).finding().severity()).isEqualTo(AlertSeverity.MEDIUM);
    }

    @Test
    void assessedWithoutRisks_isClear() {
        var op = operation(1, OperationType.HARVESTING, TODAY.plusDays(1));
        when(assess.assessOperation(any(), any(), any(), any())).thenReturn(assessed(List.of(), null));

        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.CLEAR);
    }

    @Test
    void forecastWithoutAppliedRule_isNotAssessed_neverClear() {
        var op = operation(1, OperationType.SPRAYING, TODAY.plusDays(1));
        when(assess.assessOperation(any(), any(), any(), any()))
                .thenReturn(assessedWithoutRule(null));

        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
    }

    @Test
    void noForecastOrUnavailable_isNotAssessed_neverClear() {
        var op = operation(1, OperationType.HARVESTING, TODAY.plusDays(1));
        when(assess.assessOperation(any(), any(), any(), any()))
                .thenReturn(noForecast("sem previsão"))
                .thenReturn(unavailable("fora do ar"));

        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
        assertThat(adapter.check(op).status()).isEqualTo(WeatherCheck.Status.NOT_ASSESSED);
    }

    private static OperationWeatherView assessed(List<WeatherRiskView> risks, DailyForecastView forecast) {
        return new OperationWeatherView(WeatherAvailability.AVAILABLE, risks, forecast, null, true);
    }

    private static OperationWeatherView assessedWithoutRule(DailyForecastView forecast) {
        return new OperationWeatherView(WeatherAvailability.AVAILABLE, List.of(), forecast, null, false);
    }

    private static OperationWeatherView noForecast(String reason) {
        return new OperationWeatherView(WeatherAvailability.NO_FORECAST, List.of(), null, reason, false);
    }

    private static OperationWeatherView unavailable(String reason) {
        return new OperationWeatherView(WeatherAvailability.UNAVAILABLE, List.of(), null, reason, false);
    }
}
