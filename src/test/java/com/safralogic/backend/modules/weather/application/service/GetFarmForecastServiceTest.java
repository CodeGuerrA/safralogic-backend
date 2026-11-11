package com.safralogic.backend.modules.weather.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.FarmForecast;
import com.safralogic.backend.modules.weather.domain.model.ForecastAvailability;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;

@ExtendWith(MockitoExtension.class)
class GetFarmForecastServiceTest {

    @Mock
    private FarmModuleFacade farmModuleFacade;
    @Mock
    private GeocodingPort geocodingPort;
    @Mock
    private WeatherForecastPort weatherForecastPort;

    private GetFarmForecastService service;

    @BeforeEach
    void buildService() {
        service = new GetFarmForecastService(farmModuleFacade, new FarmCoordinatesResolver(geocodingPort),
                weatherForecastPort);
    }

    private static final List<DailyForecast> DAYS = List.of(
            new DailyForecast(LocalDate.of(2026, 11, 5), 12.0, 0.0, 10, 60.0, 31.0, 19.0));

    @Test
    @DisplayName("Fazenda da conta com coordenada devolve os dias do provedor")
    void ownFarm_returnsDays() {
        Farm farm = FarmFixture.farmWithLocation();
        when(farmModuleFacade.findFarmById(1L, "user-a")).thenReturn(farm);
        when(weatherForecastPort.findForecast(any(Coordinates.class))).thenReturn(Optional.of(DAYS));

        FarmForecast result = service.execute(1L, "user-a");

        assertEquals(ForecastAvailability.AVAILABLE, result.availability());
        assertEquals(DAYS, result.days());
        verifyNoInteractions(geocodingPort);
    }

    @Test
    @DisplayName("Fazenda de outra conta: a recusa do módulo farm sobe e o provedor nem é chamado")
    void foreignFarm_isRejectedBeforeAnyLookup() {
        when(farmModuleFacade.findFarmById(99L, "user-a")).thenThrow(new IllegalStateException("not found"));

        assertThrows(IllegalStateException.class, () -> service.execute(99L, "user-a"));

        verify(weatherForecastPort, never()).findForecast(any());
        verifyNoInteractions(geocodingPort);
    }

    @Test
    @DisplayName("Provedor fora do ar: UNAVAILABLE com motivo, nunca lista vazia que pareça tranquila")
    void providerDown_isUnavailable() {
        when(farmModuleFacade.findFarmById(1L, "user-a")).thenReturn(FarmFixture.farmWithLocation());
        when(weatherForecastPort.findForecast(any(Coordinates.class))).thenReturn(Optional.empty());

        FarmForecast result = service.execute(1L, "user-a");

        assertEquals(ForecastAvailability.UNAVAILABLE, result.availability());
        assertEquals(List.of(), result.days());
    }

    @Test
    @DisplayName("Fazenda sem coordenada e cidade não localizada: UNAVAILABLE")
    void cityNotFound_isUnavailable() {
        Farm farm = FarmFixture.validFarmWithId();
        when(farmModuleFacade.findFarmById(1L, "user-a")).thenReturn(farm);
        when(geocodingPort.findCoordinates(farm.getCity(), farm.getState())).thenReturn(Optional.empty());

        FarmForecast result = service.execute(1L, "user-a");

        assertEquals(ForecastAvailability.UNAVAILABLE, result.availability());
        verify(weatherForecastPort, never()).findForecast(any());
    }
}
