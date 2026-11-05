package com.safralogic.backend.modules.weather.application.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.domain.model.FarmForecast;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Previsão de 16 dias de uma fazenda, para o app guardar no aparelho.
 *
 * A autorização é a do módulo farm: {@code findFarmById} só devolve fazenda da
 * conta do usuário e recusa as demais, então um {@code farmId} alheio nunca
 * chega ao provedor.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GetFarmForecastService {

    private final FarmModuleFacade farmModuleFacade;
    private final GeocodingPort geocodingPort;
    private final WeatherForecastPort weatherForecastPort;

    public FarmForecast execute(Long farmId, String userId) {
        Farm farm = farmModuleFacade.findFarmById(farmId, userId);
        Instant now = Instant.now();

        Optional<Coordinates> coordinates = farm.hasLocation()
                ? Optional.of(new Coordinates(farm.getLatitude(), farm.getLongitude()))
                : geocodingPort.findCoordinates(farm.getCity(), farm.getState());
        if (coordinates.isEmpty()) {
            log.warn("context=farmForecast, action=geocode, result=notFound, farmId={}", farm.getId());
            return FarmForecast.unavailable(now,
                    "Não foi possível localizar %s/%s para consultar a previsão."
                            .formatted(farm.getCity(), farm.getState()));
        }

        Optional<List<DailyForecast>> days = weatherForecastPort.findForecast(coordinates.get());
        if (days.isEmpty() || days.get().isEmpty()) {
            return FarmForecast.unavailable(now, "A previsão não está disponível agora.");
        }
        return FarmForecast.available(now, days.get());
    }
}
