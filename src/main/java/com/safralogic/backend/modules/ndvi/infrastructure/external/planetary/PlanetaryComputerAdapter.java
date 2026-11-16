package com.safralogic.backend.modules.ndvi.infrastructure.external.planetary;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.infrastructure.config.NdviProperties;
import com.safralogic.backend.modules.ndvi.infrastructure.external.SatelliteSceneProvider;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto.PointValuesResponse;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto.StacSearchResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sentinel-2 L2A (10 m, revisita de cerca de 5 dias) pelo Planetary Computer da Microsoft: o catálogo STAC
 * lista as cenas que cobrem o ponto e o serviço de dados (titiler) devolve o valor do pixel nas bandas B02
 * (azul), B04 (vermelho), B08 (infravermelho próximo) e SCL (classificação, nuvem incluída) numa chamada só.
 * Sem chave e sem baixar imagem.
 *
 * <p>Limite do provedor: HTTP 429 (por IP) ou 503 (indisponível). Ao receber um, o adapter para de consultar pelo
 * tempo do Retry-After (ou {@code cooldownSeconds}, no máximo 15 minutos) e devolve vazio, em vez de insistir e
 * piorar o bloqueio. Nenhuma mensagem de erro vai para o log: a URL leva a coordenada do talhão.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlanetaryComputerAdapter implements SatelliteSceneProvider {

    private static final VegetationSource SOURCE = new VegetationSource("Sentinel-2 L2A", 10);
    private static final int SEARCH_LIMIT = 500;
    private static final long MAX_COOLDOWN_SECONDS = 15 * 60;

    private final RestClient ndviRestClient;
    private final NdviProperties properties;
    private final AtomicReference<Instant> blockedUntil = new AtomicReference<>(Instant.EPOCH);

    @Override
    public boolean isEnabled() {
        return properties.enabled();
    }

    @Override
    public boolean isPaused() {
        return isCoolingDown();
    }

    @Override
    public VegetationSource source() {
        return SOURCE;
    }

    @Override
    public Optional<List<SatelliteScene>> findScenes(GeoPoint point, LocalDate from, LocalDate to) {
        if (isCoolingDown()) {
            return Optional.empty();
        }
        Map<String, Object> body = Map.of(
                "collections", List.of(properties.collection()),
                "intersects", Map.of("type", "Point", "coordinates", List.of(point.longitude(), point.latitude())),
                "datetime", from + "T00:00:00Z/" + to + "T23:59:59Z",
                "sortby", List.of(Map.of("field", "datetime", "direction", "asc")),
                "limit", SEARCH_LIMIT);
        try {
            Optional<StacSearchResponse> response = exchange(ndviRestClient.post()
                    .uri(URI.create(properties.stacUrl() + "/search"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body), StacSearchResponse.class);
            return response.map(StacSearchResponse::features).map(this::toScenes);
        } catch (Exception e) {
            log.warn("context=ndvi, action=findScenes, result=failed, error={}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    @Override
    public Optional<PixelReading> readPixel(GeoPoint point, SatelliteScene scene) {
        if (isCoolingDown()) {
            return Optional.empty();
        }
        // URI em vez de String: o RestClient re-codifica String tratada como template.
        URI url = UriComponentsBuilder.fromUriString(properties.dataUrl() + "/item/point/{lon},{lat}")
                .queryParam("collection", properties.collection())
                .queryParam("item", scene.id())
                .queryParam("assets", "B02")
                .queryParam("assets", "B04")
                .queryParam("assets", "B08")
                .queryParam("assets", "SCL")
                .buildAndExpand(point.longitude(), point.latitude())
                .encode()
                .toUri();
        try {
            return exchange(ndviRestClient.get().uri(url), PointValuesResponse.class).flatMap(this::toPixel);
        } catch (Exception e) {
            log.warn("context=ndvi, action=readPixel, result=failed, error={}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private <T> Optional<T> exchange(RestClient.RequestHeadersSpec<?> request, Class<T> type) {
        return request.exchange((req, res) -> {
            int status = res.getStatusCode().value();
            if (status == 429 || status == 503) {
                startCooldown(res.getHeaders());
                return Optional.<T>empty();
            }
            if (!res.getStatusCode().is2xxSuccessful()) {
                log.warn("context=ndvi, action=exchange, result=status, status={}", res.getStatusCode().value());
                return Optional.<T>empty();
            }
            return Optional.ofNullable(res.bodyTo(type));
        });
    }

    private List<SatelliteScene> toScenes(List<StacSearchResponse.Feature> features) {
        if (features == null) {
            return List.of();
        }
        return features.stream()
                .filter(f -> f.id() != null && f.properties() != null && f.properties().datetime() != null)
                .map(f -> new SatelliteScene(f.id(),
                        OffsetDateTime.parse(f.properties().datetime()).toLocalDate(),
                        f.properties().processingBaseline()))
                .toList();
    }

    /** Vazio quando faltam bandas na resposta. Valor nulo (pixel mascarado) vira 0 = "sem dado". */
    private Optional<PixelReading> toPixel(PointValuesResponse response) {
        if (response.values() == null || response.bandNames() == null
                || response.values().size() != response.bandNames().size()) {
            return Optional.empty();
        }
        Optional<Double> blue = band(response, "B02_b1");
        Optional<Double> red = band(response, "B04_b1");
        Optional<Double> nir = band(response, "B08_b1");
        Optional<Double> scl = band(response, "SCL_b1");
        if (blue.isEmpty() || red.isEmpty() || nir.isEmpty() || scl.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PixelReading(blue.get(), red.get(), nir.get(), scl.get().intValue()));
    }

    private static Optional<Double> band(PointValuesResponse response, String name) {
        int index = response.bandNames().indexOf(name);
        if (index < 0) {
            return Optional.empty();
        }
        Double value = response.values().get(index);
        return Optional.of(value == null ? 0.0 : value);
    }

    private boolean isCoolingDown() {
        return Instant.now().isBefore(blockedUntil.get());
    }

    private void startCooldown(HttpHeaders headers) {
        long seconds = properties.cooldownSeconds();
        String retryAfter = headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (retryAfter != null) {
            try {
                seconds = Math.max(seconds, Long.parseLong(retryAfter.trim()));
            } catch (NumberFormatException ignored) {
                // Retry-After em data HTTP: fica o tempo padrão.
            }
        }
        seconds = Math.min(seconds, MAX_COOLDOWN_SECONDS);
        blockedUntil.set(Instant.now().plus(Duration.ofSeconds(seconds)));
        log.warn("context=ndvi, action=throttled, result=cooldown, seconds={}", seconds);
    }
}
