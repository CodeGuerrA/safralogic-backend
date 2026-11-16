package com.safralogic.backend.modules.weather.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.ForecastAvailability;
import com.safralogic.backend.modules.weather.domain.model.OperationWeatherAssessment;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

/**
 * Testes unitários para {@link AssessOperationWeatherService}.
 *
 * O foco é a origem da coordenada: fazenda localizada deve dispensar o
 * geocoding por cidade, que devolve o centro do município.
 */
@ExtendWith(MockitoExtension.class)
class AssessOperationWeatherServiceTest {

    @Mock
    private FieldModuleFacade fieldModuleFacade;

    @Mock
    private FarmModuleFacade farmModuleFacade;

    @Mock
    private GeocodingPort geocodingPort;

    @Mock
    private WeatherForecastPort weatherForecastPort;

    @Mock
    private OperationWeatherRiskAnalyzer riskAnalyzer;

    private AssessOperationWeatherService service;

    @BeforeEach
    void buildService() {
        service = new AssessOperationWeatherService(fieldModuleFacade, farmModuleFacade,
                new FarmCoordinatesResolver(geocodingPort), weatherForecastPort, riskAnalyzer);
    }

    private Field fieldOnFarm1() {
        return Field.builder()
                .id(10L)
                .farmId(1L)
                .identification("Talhão 1")
                .build();
    }

    private void stubFieldAndFarm(Farm farm) {
        when(fieldModuleFacade.findFieldById(10L, "user-test")).thenReturn(fieldOnFarm1());
        when(farmModuleFacade.findFarmById(1L, "user-test")).thenReturn(farm);
    }

    @Test
    @DisplayName("Fazenda com coordenada não deve chamar o geocoding por cidade")
    void assessWeather_farmWithCoordinates_naoChamaGeocoding() {
        // Arrange
        Farm farm = FarmFixture.farmWithLocation();
        stubFieldAndFarm(farm);
        when(weatherForecastPort.findDailyForecast(any(Coordinates.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        // Act
        service.execute(10L, OperationType.SPRAYING, LocalDate.of(2026, 8, 20), "user-test");

        // Assert — o ganho principal do SP-1
        verify(geocodingPort, never()).findCoordinates(anyString(), anyString());
        verify(weatherForecastPort).findDailyForecast(
                eq(new Coordinates(-13.452134, -56.089201)), any(LocalDate.class));
    }

    @Test
    @DisplayName("Fazenda sem coordenada deve cair no geocoding por cidade")
    void assessWeather_farmWithoutCoordinates_usaGeocodingComoFallback() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        stubFieldAndFarm(farm);
        when(geocodingPort.findCoordinates("Uberlândia", "MG"))
                .thenReturn(Optional.of(new Coordinates(-18.918, -48.277)));
        when(weatherForecastPort.findDailyForecast(any(Coordinates.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        // Act
        service.execute(10L, OperationType.SPRAYING, LocalDate.of(2026, 8, 20), "user-test");

        // Assert — comportamento de hoje preservado
        verify(geocodingPort).findCoordinates("Uberlândia", "MG");
    }

    @Test
    @DisplayName("Previsão sem o dado que a regra usa: sem previsão, nunca 'sem risco'")
    void assessWeather_missingVariable_isNoForecast_andTheRulesAreNotApplied() {
        stubFieldAndFarm(FarmFixture.farmWithLocation());
        DailyForecast incomplete = new DailyForecast(LocalDate.of(2026, 8, 20), null, 0.0, 10, 60.0, 30.0, 18.0);
        when(weatherForecastPort.findDailyForecast(any(Coordinates.class), any(LocalDate.class)))
                .thenReturn(Optional.of(incomplete));
        when(riskAnalyzer.hasRule(OperationType.SPRAYING)).thenReturn(true);
        when(riskAnalyzer.missingVariables(OperationType.SPRAYING, incomplete)).thenReturn(List.of("vento"));

        OperationWeatherAssessment result = service.execute(10L, OperationType.SPRAYING,
                LocalDate.of(2026, 8, 20), "user-test");

        assertEquals(ForecastAvailability.NO_FORECAST, result.availability());
        assertTrue(result.reason().contains("vento"));
        assertFalse(result.isSafe());
        verify(riskAnalyzer, never()).analyze(any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = OperationType.class, names = {"FERTILIZING", "LIMING", "OTHER"})
    @DisplayName("Tipo sem regra: há previsão, mas nada foi avaliado e o resultado não é seguro")
    void assessWeather_typeWithoutRule_isNotSafe(OperationType type) {
        stubFieldAndFarm(FarmFixture.farmWithLocation());
        DailyForecast day = new DailyForecast(LocalDate.of(2026, 8, 20), 5.0, 0.0, 10, 60.0, 30.0, 18.0);
        when(weatherForecastPort.findDailyForecast(any(Coordinates.class), any(LocalDate.class)))
                .thenReturn(Optional.of(day));
        when(riskAnalyzer.hasRule(type)).thenReturn(false);

        OperationWeatherAssessment result = service.execute(10L, type, LocalDate.of(2026, 8, 20), "user-test");

        assertEquals(ForecastAvailability.AVAILABLE, result.availability());
        assertFalse(result.rulesApplied());
        assertFalse(result.isSafe());
        assertTrue(result.risks().isEmpty());
        verify(riskAnalyzer, never()).analyze(any(), any());
    }
}
