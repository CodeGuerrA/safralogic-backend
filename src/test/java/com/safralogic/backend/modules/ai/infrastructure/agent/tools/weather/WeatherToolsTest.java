package com.safralogic.backend.modules.ai.infrastructure.agent.tools.weather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmNameResolver;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.facade.WeatherAssistantAccess;
import com.safralogic.backend.modules.weather.domain.dto.DailyForecastView;
import com.safralogic.backend.modules.weather.domain.dto.FarmForecastView;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;
import com.safralogic.backend.modules.weather.domain.dto.WeatherAvailability;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskLevel;
import com.safralogic.backend.modules.weather.domain.dto.WeatherRiskView;

/** Clima pelo chat: o texto sai do servidor, "sem previsão" nunca vira "sem risco", e o dono vem do contexto. */
class WeatherToolsTest {

    private static final String USER = "kc-dono";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 27);

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver fields = mock(FieldNameResolver.class);
    private final FarmNameResolver farms = mock(FarmNameResolver.class);
    private final WeatherAssistantAccess weather = mock(WeatherAssistantAccess.class);
    private final WeatherTools tools = new WeatherTools(bus, fields, farms, weather);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();

    private static DailyForecastView day(LocalDate date) {
        return new DailyForecastView(date, 28.0, 1.2, 40, 70.0, 31.0, 19.0);
    }

    private void fieldIsFound() {
        when(fields.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
    }

    @Test
    void bothToolsAnswerDirectlyToTheUser() throws Exception {
        for (String name : List.of("assessOperationWeatherRisk", "getFarmForecast")) {
            Method method = java.util.Arrays.stream(WeatherTools.class.getDeclaredMethods())
                    .filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
            assertThat(method.getAnnotation(Tool.class).returnDirect()).as(name).isTrue();
        }
    }

    @Test
    void risk_listsEachRiskWithItsLevel_forTheFieldOfTheContextUser() {
        fieldIsFound();
        when(weather.assessOperation(3L, OperationType.SPRAYING, DAY, USER)).thenReturn(assessed(List.of(new WeatherRiskView(WeatherRiskLevel.HIGH, "Vento de 28 km/h: risco de deriva.")), day(DAY)));

        String text = tools.assessOperationWeatherRisk("Talhão 1", OperationType.SPRAYING, "2026-11-27", context);

        assertThat(text).contains("Pulverização").contains("Talhão 1").contains("27/11/2026")
                .contains("Alto").contains("Vento de 28 km/h: risco de deriva.");
        verify(weather).assessOperation(3L, OperationType.SPRAYING, DAY, USER);
    }

    @Test
    void risk_noRiskWithForecastAndRule_saysNoRuleWasTriggered_notThatItIsSafeToGo() {
        fieldIsFound();
        when(weather.assessOperation(3L, OperationType.SPRAYING, DAY, USER))
                .thenReturn(assessed(List.of(), day(DAY)));

        String text = tools.assessOperationWeatherRisk("Talhão 1", OperationType.SPRAYING, "2026-11-27", context);

        assertThat(text).contains("Nenhum risco climático identificado");
    }

    @Test
    void risk_noForecast_neverReadsAsSafe() {
        fieldIsFound();
        when(weather.assessOperation(3L, OperationType.SPRAYING, DAY, USER))
                .thenReturn(noForecast("Sem previsão disponível para 2026-11-27."));

        String text = tools.assessOperationWeatherRisk("Talhão 1", OperationType.SPRAYING, "2026-11-27", context);

        assertThat(text).contains("Sem previsão disponível").contains("não significa que a operação é segura")
                .doesNotContain("Nenhum risco");
    }

    @Test
    void risk_typeWithoutRule_saysNothingWasEvaluated() {
        fieldIsFound();
        when(weather.assessOperation(3L, OperationType.LIMING, DAY, USER))
                .thenReturn(assessedWithoutRule(day(DAY)));

        String text = tools.assessOperationWeatherRisk("Talhão 1", OperationType.LIMING, "2026-11-27", context);

        assertThat(text).contains("Não há regra de clima para Calagem").doesNotContain("Nenhum risco");
    }

    @Test
    void risk_invalidDate_isRefusedWithoutTouchingTheWeather() {
        fieldIsFound();

        String text = tools.assessOperationWeatherRisk("Talhão 1", OperationType.SPRAYING, "amanhã", context);

        assertThat(text).contains("AAAA-MM-DD");
        verifyNoInteractions(weather);
    }

    @Test
    void risk_fieldNotFound_offersOptionsAndDoesNotCallTheWeather() {
        when(fields.resolve(USER, "Talhão 9")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Talhão 9' não encontrado para este usuário.", List.of("Talhão 1")));

        String text = tools.assessOperationWeatherRisk("Talhão 9", OperationType.SPRAYING, "2026-11-27", context);

        assertThat(text).contains("Escolha uma das opções");
        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\""));
        verify(weather, never()).assessOperation(any(), any(), any(), any());
    }

    @Test
    void risk_anotherUsersField_failsAsNotFound_noWeatherDataLeaks() {
        fieldIsFound();
        when(weather.assessOperation(3L, OperationType.SPRAYING, DAY, USER))
                .thenThrow(new com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException(
                        com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode.OPERATION_NOT_FOUND,
                        "Talhão não encontrado", 3L));

        String text = tools.assessOperationWeatherRisk("Talhão 1", OperationType.SPRAYING, "2026-11-27", context);

        assertThat(text).contains("Talhão não encontrado");
    }

    @Test
    void forecast_showsTheNextDays_inATable() {
        Farm farm = Farm.builder().id(4L).name("Boa Vista").build();
        when(farms.resolve(USER, "Boa Vista")).thenReturn(new FarmNameResolver.Resolution(farm, null, List.of()));
        when(weather.farmForecast(4L, USER)).thenReturn(new FarmForecastView(WeatherAvailability.AVAILABLE, Instant.EPOCH,
                List.of(day(DAY), day(DAY.plusDays(1))), null));

        String text = tools.getFarmForecast("Boa Vista", context);

        assertThat(text).contains("Boa Vista").contains("27/11/2026").contains("28/11/2026").contains("| Data |")
                .contains("28").contains("1,2");
    }

    @Test
    void forecast_unavailable_saysWhy() {
        Farm farm = Farm.builder().id(4L).name("Boa Vista").build();
        when(farms.resolve(USER, "Boa Vista")).thenReturn(new FarmNameResolver.Resolution(farm, null, List.of()));
        when(weather.farmForecast(4L, USER)).thenReturn(new FarmForecastView(WeatherAvailability.UNAVAILABLE, Instant.EPOCH, List.of(), "A fazenda não foi localizada."));

        assertThat(tools.getFarmForecast("Boa Vista", context)).contains("Previsão indisponível")
                .contains("A fazenda não foi localizada.");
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
