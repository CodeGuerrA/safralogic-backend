package com.safralogic.backend.modules.weather.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;

import lombok.RequiredArgsConstructor;

/**
 * Fonte única da coordenada usada na consulta de previsão e da mensagem quando ela não existe.
 *
 * A coordenada própria da fazenda tem precedência: o geocoding por cidade devolve o CENTRO DO MUNICÍPIO,
 * que em municípios grandes do agro pode ficar dezenas de quilômetros do talhão, e chuva convectiva é
 * local. O geocoding permanece como fallback para fazendas ainda não localizadas.
 */
@Service
@RequiredArgsConstructor
public class FarmCoordinatesResolver {

    private final GeocodingPort geocodingPort;

    public Optional<Coordinates> resolve(Farm farm) {
        if (farm.hasLocation()) {
            return Optional.of(new Coordinates(farm.getLatitude(), farm.getLongitude()));
        }
        return geocodingPort.findCoordinates(farm.getCity(), farm.getState());
    }

    public String notFoundMessage(Farm farm) {
        return "Não foi possível localizar %s/%s para consultar a previsão."
                .formatted(farm.getCity(), farm.getState());
    }
}
