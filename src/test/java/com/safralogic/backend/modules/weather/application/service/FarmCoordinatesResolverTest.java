package com.safralogic.backend.modules.weather.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;

/** A regra "coordenada da fazenda, senão geocodificação" e a mensagem de erro moram só aqui. */
class FarmCoordinatesResolverTest {

    private final GeocodingPort geocodingPort = mock(GeocodingPort.class);
    private final FarmCoordinatesResolver resolver = new FarmCoordinatesResolver(geocodingPort);

    @Test
    void farmWithLocation_usesItsOwnCoordinates_withoutGeocoding() {
        Optional<Coordinates> result = resolver.resolve(FarmFixture.farmWithLocation());

        assertThat(result).contains(new Coordinates(-13.452134, -56.089201));
        verify(geocodingPort, never()).findCoordinates(anyString(), anyString());
    }

    @Test
    void farmWithoutLocation_fallsBackToGeocodingByCityAndState() {
        Farm farm = FarmFixture.validFarmWithId();
        when(geocodingPort.findCoordinates("Uberlândia", "MG")).thenReturn(Optional.of(new Coordinates(-18.9, -48.2)));

        assertThat(resolver.resolve(farm)).contains(new Coordinates(-18.9, -48.2));
    }

    @Test
    void notFoundMessage_namesCityAndState() {
        assertThat(resolver.notFoundMessage(FarmFixture.validFarmWithId()))
                .isEqualTo("Não foi possível localizar Uberlândia/MG para consultar a previsão.");
    }
}
