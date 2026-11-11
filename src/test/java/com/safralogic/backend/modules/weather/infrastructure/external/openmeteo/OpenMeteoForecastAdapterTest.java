package com.safralogic.backend.modules.weather.infrastructure.external.openmeteo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.model.DailyForecast;
import com.safralogic.backend.modules.weather.infrastructure.config.OpenMeteoProperties;
import com.safralogic.backend.modules.weather.infrastructure.config.WeatherHttpConfig;
import com.sun.net.httpserver.HttpServer;

/**
 * Dado que o provedor não trouxe continua ausente: virar 0 km/h de vento ou 0% de umidade faria a avaliação
 * concluir "sem deriva" sobre um dado que não existe. O servidor do provedor é um dublê local.
 */
class OpenMeteoForecastAdapterTest {

    private static final String BODY = """
            {"daily":{
              "time":["2026-11-20","2026-11-21"],
              "wind_speed_10m_max":[12.5,null],
              "precipitation_sum":[1.2,0.0],
              "precipitation_probability_max":[40],
              "relative_humidity_2m_mean":[null,55.0],
              "temperature_2m_max":[31.0,30.0],
              "temperature_2m_min":[19.0,18.0]}}
            """;

    private static final OpenMeteoProperties PROPERTIES = new OpenMeteoProperties("https://provedor.test/v1/forecast",
            "https://provedor.test/geo", 16, 5, 5, 15);

    private OpenMeteoForecastAdapter adapterAnswering(String body) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(anything()).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        OpenMeteoProperties properties = new OpenMeteoProperties("https://provedor.test/v1/forecast",
                "https://provedor.test/geo", 16, 5, 5, 15);
        return new OpenMeteoForecastAdapter(builder.build(), properties);
    }

    @Test
    void missingValues_stayMissing_theyDoNotBecomeZero() {
        Optional<DailyForecast> day = adapterAnswering(BODY)
                .findDailyForecast(new Coordinates(-13.4, -56.0), LocalDate.of(2026, 11, 21));

        assertThat(day).isPresent();
        assertThat(day.get().maxWindSpeedKmh()).isNull();
        assertThat(day.get().precipitationProbabilityPercent()).isNull();
        assertThat(day.get().meanHumidityPercent()).isEqualTo(55.0);
        assertThat(day.get().precipitationMm()).isEqualTo(0.0);
    }

    @Test
    void malformedDateFromTheProvider_isAProviderFailure_notAnException() {
        String malformed = """
                {"daily":{"time":["2026-11-20","20/11/2026"],
                  "wind_speed_10m_max":[12.5,10.0],"precipitation_sum":[1.2,0.0]}}
                """;

        Optional<List<DailyForecast>> days = adapterAnswering(malformed).findForecast(new Coordinates(-13.4, -56.0));

        assertThat(days).isEmpty();
    }

    @Test
    void httpError_meansNoForecast_notAnException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(anything()).andRespond(withServerError());
        OpenMeteoForecastAdapter adapter = new OpenMeteoForecastAdapter(builder.build(), PROPERTIES);

        assertThat(adapter.findForecast(new Coordinates(-13.4, -56.0))).isEmpty();
    }

    @Test
    void rateLimit_meansNoForecast_notAnException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(anything()).andRespond(withTooManyRequests());
        OpenMeteoForecastAdapter adapter = new OpenMeteoForecastAdapter(builder.build(), PROPERTIES);

        assertThat(adapter.findDailyForecast(new Coordinates(-13.4, -56.0), LocalDate.of(2026, 11, 20))).isEmpty();
    }

    @Test
    void networkFailure_meansNoForecast_notAnException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(anything()).andRespond(request -> {
            throw new IOException("Read timed out");
        });
        OpenMeteoForecastAdapter adapter = new OpenMeteoForecastAdapter(builder.build(), PROPERTIES);

        assertThat(adapter.findForecast(new Coordinates(-13.4, -56.0))).isEmpty();
    }

    @Test
    void responseWithoutDailyBlock_meansNoForecast() {
        String body = "{\"latitude\":-13.4}";

        assertThat(adapterAnswering(body).findForecast(new Coordinates(-13.4, -56.0))).isEmpty();
        assertThat(adapterAnswering(body).findDailyForecast(new Coordinates(-13.4, -56.0), LocalDate.of(2026, 11, 20)))
                .isEmpty();
    }

    @Test
    void emptyBody_meansNoForecast() {
        assertThat(adapterAnswering("").findForecast(new Coordinates(-13.4, -56.0))).isEmpty();
    }

    @Test
    void dateOutsideTheForecastWindow_meansNoForecast_neverNoRisk() {
        Optional<DailyForecast> day = adapterAnswering(BODY)
                .findDailyForecast(new Coordinates(-13.4, -56.0), LocalDate.of(2026, 12, 25));

        assertThat(day).isEmpty();
    }

    @Test
    void aSlowProvider_isAbandonedAtTheReadTimeout_andMeansNoForecast() throws IOException {
        HttpServer provider = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        provider.createContext("/", exchange -> {
            try {
                Thread.sleep(4_000);
                exchange.sendResponseHeaders(200, -1);
            } catch (InterruptedException | IOException ignored) {
                // o cliente já desistiu
            } finally {
                exchange.close();
            }
        });
        provider.start();
        try {
            OpenMeteoProperties properties = new OpenMeteoProperties(
                    "http://127.0.0.1:" + provider.getAddress().getPort() + "/v1/forecast",
                    "http://127.0.0.1/geo", 16, 1, 1, 15);
            OpenMeteoForecastAdapter adapter = new OpenMeteoForecastAdapter(
                    new WeatherHttpConfig(properties).weatherRestClient(), properties);

            long start = System.nanoTime();
            Optional<List<DailyForecast>> days = adapter.findForecast(new Coordinates(-13.4, -56.0));
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;

            assertThat(days).isEmpty();
            assertThat(elapsedMs).as("desiste no timeout de 1 s, sem esperar os 4 s do provedor").isLessThan(3_500);
        } finally {
            provider.stop(0);
        }
    }

    @Test
    void presentValues_areKept_andNullHumidityOfTheFirstDayStaysMissing() {
        Optional<DailyForecast> day = adapterAnswering(BODY)
                .findDailyForecast(new Coordinates(-13.4, -56.0), LocalDate.of(2026, 11, 20));

        assertThat(day.get().maxWindSpeedKmh()).isEqualTo(12.5);
        assertThat(day.get().precipitationProbabilityPercent()).isEqualTo(40);
        assertThat(day.get().meanHumidityPercent()).isNull();
    }
}
