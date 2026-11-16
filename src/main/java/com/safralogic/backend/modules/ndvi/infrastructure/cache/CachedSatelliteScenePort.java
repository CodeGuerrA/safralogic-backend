package com.safralogic.backend.modules.ndvi.infrastructure.cache;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;
import com.safralogic.backend.modules.ndvi.infrastructure.external.SatelliteSceneProvider;

/**
 * Cache assíncrono na frente do provedor: a série de um talhão não muda a cada abertura da ficha, e o
 * provedor limita as consultas anônimas.
 *
 * <p>O cache guarda o futuro em voo, não só o valor pronto. Uma cena pedida por dois usuários, ou pela mesma
 * ficha a cada nova pergunta enquanto a primeira leitura ainda corre, é lida uma vez só. A chamada HTTP roda
 * no pool de leituras ({@code executor}), nunca dentro do {@code get} do cache: o {@code get} só registra o
 * futuro. Pool e fila cheios viram futuro com {@link RejectedExecutionException} (pendente, nunca exceção para
 * quem chamou), e o Caffeine não guarda futuro que terminou com exceção ou vazio.
 *
 * <p>Dois caches. A lista de cenas vale poucas horas (entra imagem nova a cada poucos dias) e é pedida por MESES
 * inteiros: a chave leva o mês inicial e o final, então "últimos 150 dias" de hoje e de amanhã são a mesma
 * consulta. A leitura de uma cena vale dias: a cena já processada não muda. A chave leva o quadrado: o centro arredondado a
 * 4 casas (cerca de 11 m, a largura do pixel) e o lado em metros e não leva dono: é dado público por lugar, e a posse do talhão é
 * conferida antes, no serviço.
 *
 * <p>Só guarda resposta que veio: falha do provedor (vazio) não é guardada, então a próxima consulta tenta de
 * novo e "não sei" nunca vira "sem imagem".
 *
 * <p>Sem anotação do Spring: quem monta o bean é o NdviPortConfig.
 */
public class CachedSatelliteScenePort implements SatelliteScenePort {

    private static final double ROUNDING_FACTOR = 10_000.0;

    private record SceneListKey(GeoPoint point, YearMonth from, YearMonth to) {
    }

    /** O quadrado lido: centro arredondado e lado em metros inteiros. Dois lados diferentes são leituras diferentes. */
    private record AreaKey(GeoPoint center, long sideMeters) {
    }

    private record ReadingKey(AreaKey area, String sceneId) {
    }

    private final SatelliteSceneProvider provider;
    private final Executor executor;
    private final AsyncCache<SceneListKey, List<SatelliteScene>> sceneLists;
    private final AsyncCache<ReadingKey, AreaReading> readings;

    public CachedSatelliteScenePort(SatelliteSceneProvider provider, Executor executor, Duration sceneListTtl,
            int maxSceneLists, Duration readingTtl, int maxReadings, Ticker ticker) {
        this.provider = provider;
        this.executor = executor;
        this.sceneLists = Caffeine.newBuilder().expireAfterWrite(sceneListTtl).maximumSize(maxSceneLists)
                .ticker(ticker).buildAsync();
        this.readings = Caffeine.newBuilder().expireAfterWrite(readingTtl).maximumSize(maxReadings)
                .ticker(ticker).buildAsync();
    }

    @Override
    public boolean isEnabled() {
        return provider.isEnabled();
    }

    @Override
    public boolean isPaused() {
        return provider.isPaused();
    }

    @Override
    public VegetationSource source() {
        return provider.source();
    }

    @Override
    public CompletableFuture<Optional<List<SatelliteScene>>> findScenes(GeoPoint point, LocalDate from,
            LocalDate to) {
        SceneListKey key = new SceneListKey(rounded(point), YearMonth.from(from), YearMonth.from(to));
        return sceneLists.get(key, (k, ignored) -> submit(() -> provider
                .findScenes(k.point(), k.from().atDay(1), k.to().atEndOfMonth()).orElse(null)))
                .thenApply(Optional::ofNullable);
    }

    @Override
    public CompletableFuture<Optional<AreaReading>> readArea(ReadingArea area, SatelliteScene scene) {
        ReadingKey key = new ReadingKey(new AreaKey(rounded(area.center()), Math.round(area.sideMeters())),
                scene.id());
        return readings.get(key, (k, ignored) -> submit(() -> provider.readArea(area, scene).orElse(null)))
                .thenApply(Optional::ofNullable);
    }

    /** Só agenda no pool; pool e fila cheios dão um futuro com exceção, que o cache não guarda. */
    private <T> CompletableFuture<T> submit(Supplier<T> call) {
        try {
            return CompletableFuture.supplyAsync(call, executor);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private static GeoPoint rounded(GeoPoint point) {
        return new GeoPoint(round(point.latitude()), round(point.longitude()));
    }

    private static double round(double value) {
        return Math.round(value * ROUNDING_FACTOR) / ROUNDING_FACTOR;
    }
}
