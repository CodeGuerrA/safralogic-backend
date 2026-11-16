package com.safralogic.backend.modules.ndvi.infrastructure.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.infrastructure.config.NdviProperties;
import com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.PlanetaryComputerAdapter;

class PlanetaryComputerAdapterTest {

    private static final NdviProperties PROPERTIES = new NdviProperties(true, "https://stac.test/v1",
            "https://data.test/v1", "sentinel-2-l2a", 3, 10, 6, 20, 366, 6, 7, 60, 300, 20, 4);
    private static final GeoPoint POINT = new GeoPoint(-13.452134, -56.089201);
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
     * Formato da resposta de /item/point (titiler.core, modelo Point): {"coordinates":[lon,lat],
     * "values":[...],"band_names":[...]}, com valor nulo onde a máscara do pixel é zero. Fonte:
     * https://developmentseed.org/titiler/endpoints/stac/ (endpoint /point) e a especificação do
     * Planetary Computer em https://planetarycomputer.microsoft.com/api/data/v1/docs. Os nomes das bandas
     * ("B02_b1") são o ativo mais o índice da banda, como o titiler os devolve.
     */
    @Test
    void readPixel_mapsBandsByName() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> assertThat(r.getURI().toString())
                .contains("/item/point/-56.089201,-13.452134")
                .contains("item=S2B_x")).andRespond(withSuccess("""
                {"coordinates":[-56.089201,-13.452134],"values":[1329.0,1282.0,6933.0,4.0],
                 "band_names":["B02_b1","B04_b1","B08_b1","SCL_b1"]}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.readPixel(POINT, SCENE)).contains(new PixelReading(1329, 1282, 6933, 4));
    }

    @Test
    void throttling_stopsFurtherCalls_untilTheCooldownEnds() {
        PlanetaryComputerAdapter adapter = adapter();
        // Um único pedido esperado: o segundo não pode chegar ao provedor.
        server.expect(once(), r -> { }).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "90"));

        assertThat(adapter.readPixel(POINT, SCENE)).isEmpty();
        assertThat(adapter.readPixel(POINT, SCENE)).isEmpty();
        assertThat(adapter.findScenes(POINT, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 8, 1))).isEmpty();
        server.verify();
    }

    @Test
    void serviceUnavailable_isTreatedLikeThrottling() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(adapter.readPixel(POINT, SCENE)).isEmpty();
        assertThat(adapter.isPaused()).isTrue();
        assertThat(adapter.readPixel(POINT, SCENE)).isEmpty();
        server.verify();
    }

    @Test
    void retryAfterIsCappedAtFifteenMinutes() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(
                withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "86400"));

        adapter.readPixel(POINT, SCENE);

        java.util.concurrent.atomic.AtomicReference<java.time.Instant> until = (java.util.concurrent.atomic.AtomicReference<java.time.Instant>) org.springframework.test.util.ReflectionTestUtils
                .getField(adapter, "blockedUntil");
        assertThat(until.get()).isBefore(java.time.Instant.now().plusSeconds(15 * 60 + 5));
    }

    @Test
    void serverError_isAProviderFailure_notAnException() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThat(adapter.readPixel(POINT, SCENE)).isEmpty();
    }

    @Test
    void maskedPixel_becomesNoData() {
        PlanetaryComputerAdapter adapter = adapter();
        server.expect(once(), r -> { }).andRespond(withSuccess("""
                {"values":[null,null,null,0.0],"band_names":["B02_b1","B04_b1","B08_b1","SCL_b1"]}
                """, MediaType.APPLICATION_JSON));

        assertThat(adapter.readPixel(POINT, SCENE)).contains(new PixelReading(0, 0, 0, 0));
    }
}
