package com.safralogic.backend.modules.ndvi.infrastructure.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.service.ReadingAreaCalculator;
import com.safralogic.backend.modules.ndvi.infrastructure.config.NdviProperties;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.PlanetaryComputerAdapter;

class PlanetaryComputerAdapterTest {

    private static final NdviProperties PROPERTIES = new NdviProperties(true, "https://stac.test/v1",
            "https://data.test/v1", "sentinel-2-l2a", 3, 10, 6, 20, 366, 6, 7, 60, 300, 20, 4);
    private static final GeoPoint POINT = new GeoPoint(-13.452134, -56.089201);
    private static final ReadingArea AREA = new ReadingAreaCalculator().around(new GeoPoint(-23.3, -51.0),
            new java.math.BigDecimal("120"));
    private static final SatelliteScene SCENE = new SatelliteScene("S2B_x", LocalDate.of(2026, 5, 5), "05.12");

    private MockRestServiceServer server;

    private PlanetaryComputerAdapter adapter() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return new PlanetaryComputerAdapter(builder.build(), PROPERTIES);
    }

    @Test
    void findScenes_readsIdDateAndBaseline() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(requestTo("https://stac.test/v1/search")).andRespond(withSuccess("""
                {"features":[{"id":"S2B_x","properties":{"datetime":"2026-05-05T13:56:59.024000Z",
                 "s2:processing_baseline":"05.12","eo:cloud_cover":1.3}}]}
                """, MediaType.APPLICATION_JSON));

        Optional<List<SatelliteScene>> scenes = adapter.findScenes(POINT, LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 8, 1));

        assertThat(scenes).contains(List.of(SCENE));
    }

    /*
     * A resposta é a gravada de verdade no Planetary Computer (POST /item/statistics, 05/02/2026, cena
     * S2B_MSIL2A_20260205T133139_R081_T22KDV, quadrado de 50 m no ponto genérico -23,3 / -51,0): 42 pixels com
     * dado, 32 deles limpos. Fonte do contrato: https://developmentseed.org/titiler/endpoints/stac/ (/statistics).
     */
    @Test
    void readArea_postsAFeatureAndReadsTheMeansOfTheSquare() throws Exception {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), requestTo(org.hamcrest.Matchers.startsWith("https://data.test/v1/item/statistics?")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(r -> {
                    Map<String, String> query = UriComponentsBuilder.fromUri(r.getURI()).build().getQueryParams()
                            .toSingleValueMap();
                    assertThat(query).containsEntry("collection", "sentinel-2-l2a")
                            .containsEntry("item", "S2B_x").containsEntry("asset_as_band", "true");
                    assertThat(UriUtils.decode(query.get("expression"), StandardCharsets.UTF_8)).isEqualTo(
                            "((SCL>=4)&(SCL<=6))*B02;((SCL>=4)&(SCL<=6))*B04;((SCL>=4)&(SCL<=6))*B08;"
                                    + "((SCL>=4)&(SCL<=6))*1;B02;B04;B08");
                    // nada de ; * > < & cru na URL: tudo chega codificado
                    assertThat(r.getURI().getRawQuery()).doesNotContain(";", ">", "<", "(", " ");
                })
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                // Feature GeoJSON puro (o embrulho {"geojson": ...} dá 422): quadrado sul-oeste, sul-leste, ...
                .andExpect(jsonPath("$.type").value("Feature"))
                .andExpect(jsonPath("$.geometry.type").value("Polygon"))
                .andExpect(jsonPath("$.geometry.coordinates[0].length()").value(5))
                .andExpect(jsonPath("$.geometry.coordinates[0][0][0]").value(AREA.west()))
                .andExpect(jsonPath("$.geometry.coordinates[0][0][1]").value(AREA.south()))
                .andExpect(jsonPath("$.geometry.coordinates[0][2][0]").value(AREA.east()))
                .andExpect(jsonPath("$.geometry.coordinates[0][2][1]").value(AREA.north()))
                .andRespond(withSuccess(new ClassPathResource("ndvi/planetary-statistics-response.json"),
                        MediaType.APPLICATION_JSON));

        AreaReading reading = adapter.readArea(AREA, SCENE).orElseThrow();

        assertThat(reading.validPixels()).isEqualTo(42);
        assertThat(reading.clearPixels()).isEqualTo(32);
        // média dos limpos = soma(limpo*B04) / limpos; média de todos = soma(B04) / válidos
        assertThat(reading.clear().red()).isCloseTo(47965.0 / 32, within(1e-9));
        assertThat(reading.clear().blue()).isCloseTo(47914.0 / 32, within(1e-9));
        assertThat(reading.clear().nir()).isCloseTo(170732.0 / 32, within(1e-9));
        assertThat(reading.all().red()).isCloseTo(62263.0 / 42, within(1e-9));
        server.verify();
    }

    @Test
    void readArea_fullyMaskedSquare_hasNoValidPixels() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withSuccess("""
                {"type":"Feature","properties":{"statistics":{
                 "((SCL>=4)&(SCL<=6))*B02":{"sum":0.0,"count":0.0},"((SCL>=4)&(SCL<=6))*B04":{"sum":0.0,"count":0.0},
                 "((SCL>=4)&(SCL<=6))*B08":{"sum":0.0,"count":0.0},"((SCL>=4)&(SCL<=6))*1":{"sum":0.0,"count":0.0},
                 "B02":{"sum":0.0,"count":0.0},"B04":{"sum":0.0,"count":0.0},"B08":{"sum":0.0,"count":0.0}}}}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.readArea(AREA, SCENE).orElseThrow().validPixels()).isZero();
    }

    @Test
    void readArea_responseWithoutTheExpectedStatistics_isAProviderFailure() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withSuccess("""
                {"type":"Feature","properties":{"statistics":{"B04":{"sum":1.0,"count":1.0}}}}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.readArea(AREA, SCENE)).isEmpty();
    }

    @Test
    void throttling_stopsFurtherCalls_untilTheCooldownEnds() {
        PlanetaryComputerAdapter adapter = adapter();
        // Um único pedido esperado: o segundo não pode chegar ao provedor.
        server.expect(once(), r -> { }).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "90"));

        assertThat(adapter.readArea(AREA, SCENE)).isEmpty();
        assertThat(adapter.readArea(AREA, SCENE)).isEmpty();
        assertThat(adapter.findScenes(POINT, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 8, 1))).isEmpty();
        server.verify();
    }

    @Test
    void serviceUnavailable_isTreatedLikeThrottling() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(adapter.readArea(AREA, SCENE)).isEmpty();
        assertThat(adapter.isPaused()).isTrue();
        assertThat(adapter.readArea(AREA, SCENE)).isEmpty();
        server.verify();
    }

    @Test
    void retryAfterIsCappedAtFifteenMinutes() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(
                withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "86400"));

        adapter.readArea(AREA, SCENE);

        java.util.concurrent.atomic.AtomicReference<java.time.Instant> until = (java.util.concurrent.atomic.AtomicReference<java.time.Instant>) org.springframework.test.util.ReflectionTestUtils
                .getField(adapter, "blockedUntil");
        assertThat(until.get()).isBefore(java.time.Instant.now().plusSeconds(15 * 60 + 5));
    }

    @Test
    void serverError_isAProviderFailure_notAnException() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThat(adapter.readArea(AREA, SCENE)).isEmpty();
    }
}
