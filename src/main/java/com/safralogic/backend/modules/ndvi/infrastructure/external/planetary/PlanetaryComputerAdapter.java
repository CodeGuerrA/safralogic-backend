package com.safralogic.backend.modules.ndvi.infrastructure.external.planetary;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.BandMeans;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.infrastructure.config.NdviProperties;
import com.safralogic.backend.modules.ndvi.infrastructure.external.SatelliteSceneProvider;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto.AreaStatisticsResponse;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto.StacSearchResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sentinel-2 L2A (10 m, revisita de cerca de 5 dias) pelo Planetary Computer da Microsoft: o catálogo STAC
 * lista as cenas que cobrem o ponto e o serviço de dados (titiler, {@code /item/statistics}) devolve, numa
 * chamada só, a soma e a contagem dos pixels do quadrado nas bandas B02 (azul), B04 (vermelho) e B08
 * (infravermelho próximo), todas e só as sem nuvem (classificação SCL 4 a 6). Sem chave e sem baixar imagem.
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

    /** Pixel limpo = classe SCL 4 (vegetação), 5 (solo) ou 6 (água). O nome do ativo (SCL, B04), não SCL_b1. */
    private static final String CLEAR = "((SCL>=4)&(SCL<=6))";
    private static final String CLEAR_BLUE = CLEAR + "*B02";
    private static final String CLEAR_RED = CLEAR + "*B04";
    private static final String CLEAR_NIR = CLEAR + "*B08";
    private static final String CLEAR_COUNT = CLEAR + "*1";
    private static final String EXPRESSION = String.join(";", CLEAR_BLUE, CLEAR_RED, CLEAR_NIR, CLEAR_COUNT,
            "B02", "B04", "B08");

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
    public Optional<AreaReading> readArea(ReadingArea area, SatelliteScene scene) {
        if (isCoolingDown()) {
            return Optional.empty();
        }
        try {
            return exchange(ndviRestClient.post()
                    .uri(statisticsUrl(scene))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(squareFeature(area)), AreaStatisticsResponse.class).flatMap(this::toReading);
        } catch (Exception e) {
            log.warn("context=ndvi, action=readArea, result=failed, error={}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /**
     * URI montada à mão e já codificada: o RestClient re-codifica uma String tratada como template, e a expressão
     * leva {@code ; * > < & =}, que precisam chegar ao serviço como percentuais. O endereço é fixo da configuração;
     * só o id da cena (do catálogo) e a expressão (constante) entram na consulta.
     */
    private URI statisticsUrl(SatelliteScene scene) {
        String query = "collection=" + encode(properties.collection())
                + "&item=" + encode(scene.id())
                + "&asset_as_band=true"
                + "&expression=" + encode(EXPRESSION);
        return URI.create(properties.dataUrl() + "/item/statistics?" + query);
    }

    private static String encode(String value) {
        // URLEncoder deixa o * como está; o serviço aceita, mas o percentual é o que foi medido ao vivo.
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("*", "%2A");
    }

    /** Feature GeoJSON puro com o quadrado (anti-horário). O embrulho {"geojson": ...} que a OpenAPI descreve dá 422. */
    private static Map<String, Object> squareFeature(ReadingArea area) {
        List<List<Double>> ring = List.of(
                List.of(area.west(), area.south()),
                List.of(area.east(), area.south()),
                List.of(area.east(), area.north()),
                List.of(area.west(), area.north()),
                List.of(area.west(), area.south()));
        return Map.of("type", "Feature", "properties", Map.of(),
                "geometry", Map.of("type", "Polygon", "coordinates", List.of(ring)));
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

    /**
     * Vazio quando falta alguma estatística na resposta. A média dos limpos é a soma da banda mascarada pelo
     * quadro de limpos dividida pelo número de limpos; quadrado sem pixel com dado vira leitura de zero pixels.
     */
    private Optional<AreaReading> toReading(AreaStatisticsResponse response) {
        if (response.properties() == null || response.properties().statistics() == null) {
            return Optional.empty();
        }
        Map<String, AreaStatisticsResponse.Statistic> stats = response.properties().statistics();
        List<String> required = List.of(CLEAR_BLUE, CLEAR_RED, CLEAR_NIR, CLEAR_COUNT, "B02", "B04", "B08");
        for (String key : required) {
            AreaStatisticsResponse.Statistic stat = stats.get(key);
            if (stat == null || stat.sum() == null || stat.count() == null) {
                return Optional.empty();
            }
        }
        int valid = (int) Math.round(stats.get(CLEAR_COUNT).count());
        if (valid <= 0) {
            BandMeans none = new BandMeans(0, 0, 0);
            return Optional.of(new AreaReading(none, none, 0, 0));
        }
        int clear = (int) Math.round(stats.get(CLEAR_COUNT).sum());
        BandMeans clearMeans = clear <= 0 ? new BandMeans(0, 0, 0)
                : new BandMeans(stats.get(CLEAR_BLUE).sum() / clear, stats.get(CLEAR_RED).sum() / clear,
                        stats.get(CLEAR_NIR).sum() / clear);
        BandMeans allMeans = new BandMeans(stats.get("B02").sum() / valid, stats.get("B04").sum() / valid,
                stats.get("B08").sum() / valid);
        return Optional.of(new AreaReading(clearMeans, allMeans, clear, valid));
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
