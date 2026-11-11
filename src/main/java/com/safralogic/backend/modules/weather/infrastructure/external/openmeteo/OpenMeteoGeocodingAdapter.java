package com.safralogic.backend.modules.weather.infrastructure.external.openmeteo;

import java.net.URI;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.safralogic.backend.modules.weather.domain.model.BrazilianState;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;
import com.safralogic.backend.modules.weather.infrastructure.config.OpenMeteoProperties;
import com.safralogic.backend.modules.weather.infrastructure.external.openmeteo.dto.OpenMeteoGeocodingResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Resolve cidade/UF em coordenada usando o geocoding do Open-Meteo.
 *
 * Pede várias candidatas e escolhe a do estado informado: "Uberlândia" existe em
 * Minas Gerais e no Piauí, a 1.400 km de distância. Sem o desempate, a previsão
 * viria da região errada — e o agrônomo confiaria nela.
 *
 * Falha de rede ou cidade inexistente devolvem vazio, nunca exceção: clima é
 * acessório e não pode derrubar o agendamento.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OpenMeteoGeocodingAdapter implements GeocodingPort {

    private static final int CANDIDATE_COUNT = 10;
    private static final String COUNTRY_CODE = "BR";

    private final RestClient weatherRestClient;
    private final OpenMeteoProperties properties;

    @Override
    public Optional<Coordinates> findCoordinates(String city, String state) {
        if (city == null || city.isBlank()) {
            return Optional.empty();
        }

        Optional<BrazilianState> targetState = BrazilianState.parse(state);
        if (targetState.isEmpty()) {
            log.warn("context=geocoding, action=resolve, result=unknownState, state={}", state);
            return Optional.empty();
        }

        // build().toUri() em vez de toUriString(): nomes de cidade brasileiros têm
        // acento ("Uberlândia") e o RestClient trata String como TEMPLATE, re-codificando
        // o que já veio codificado (%C3%A2 vira %25C3%25A2). Com duplo encoding o
        // Open-Meteo responde sem a chave "results" — sem erro nenhum — e a falha se
        // disfarça de "cidade não encontrada". Passando URI, não há template a processar.
        URI url = UriComponentsBuilder.fromUriString(properties.geocodingUrl())
                .queryParam("name", city.trim())
                .queryParam("count", CANDIDATE_COUNT)
                .queryParam("language", "pt")
                .queryParam("format", "json")
                .queryParam("countryCode", COUNTRY_CODE)
                .encode()
                .build()
                .toUri();

        try {
            OpenMeteoGeocodingResponse response = weatherRestClient.get()
                    .uri(url)
                    .retrieve()
                    .body(OpenMeteoGeocodingResponse.class);

            if (response == null || response.results() == null) {
                return Optional.empty();
            }

            return response.results().stream()
                    // Sem latitude ou longitude a candidata não serve: o double primitivo viraria (0, 0),
                    // um ponto no Golfo da Guiné, e a previsão viria de lá.
                    .filter(result -> result.latitude() != null && result.longitude() != null)
                    .filter(result -> targetState.get().getFullName().equalsIgnoreCase(result.admin1()))
                    .findFirst()
                    .map(result -> new Coordinates(result.latitude(), result.longitude()));

        } catch (Exception e) {
            log.warn("context=geocoding, action=resolve, result=failed, city={}, error={}", city, e.getMessage());
            return Optional.empty();
        }
    }
}
