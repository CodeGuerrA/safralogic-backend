package com.safralogic.backend.modules.weather.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;

/**
 * Converte a localização textual da fazenda em coordenada.
 *
 * O estado é obrigatório e não é detalhe: existem cidades homônimas em UFs
 * diferentes (Uberlândia em MG e no PI), e resolver pela cidade sozinha traria
 * a previsão de outra região do país.
 */
public interface GeocodingPort {

    Optional<Coordinates> findCoordinates(String city, String state);
}
