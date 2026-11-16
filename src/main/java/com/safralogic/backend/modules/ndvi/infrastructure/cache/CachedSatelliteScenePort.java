package com.safralogic.backend.modules.ndvi.infrastructure.cache;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;

/**
 * Cache-aside na frente do provedor: a série de um talhão não muda a cada abertura da ficha, e o provedor
 * limita as consultas anônimas.
 *
 * <p>Dois caches. A lista de cenas de um ponto e período vale poucas horas (entra imagem nova a cada poucos
 * dias). O pixel de uma cena vale dias: a cena já processada não muda. A chave leva o ponto arredondado a 4
 * casas (cerca de 11 m, a largura do pixel), e não leva dono: é dado público por lugar, e a posse do talhão
 * é conferida antes, no serviço.
 *
 * <p>Só guarda resposta que veio: falha do provedor (vazio) não é guardada, então a próxima consulta tenta de
 * novo e "não sei" nunca vira "sem imagem". O {@code get} do Caffeine é atômico por chave: uma leitura
 * pedida por dois usuários ao mesmo tempo vai ao provedor uma vez só.
 *
 * <p>Sem anotação do Spring: quem monta o bean é o NdviPortConfig.
 */
public class CachedSatelliteScenePort implements SatelliteScenePort {

    private static final double ROUNDING_FACTOR = 10_000.0;

    private record SceneListKey(GeoPoint point, LocalDate from, LocalDate to) {
    }

    private record ReadingKey(GeoPoint point, String sceneId) {
    }

    private final SatelliteScenePort delegate;
    private final Cache<SceneListKey, List<SatelliteScene>> sceneLists;
    private final Cache<ReadingKey, PixelReading> readings;

    public CachedSatelliteScenePort(SatelliteScenePort delegate, Duration sceneListTtl, int maxSceneLists,
            Duration readingTtl, int maxReadings, Ticker ticker) {
        this.delegate = delegate;
        this.sceneLists = Caffeine.newBuilder().expireAfterWrite(sceneListTtl).maximumSize(maxSceneLists)
                .ticker(ticker).build();
        this.readings = Caffeine.newBuilder().expireAfterWrite(readingTtl).maximumSize(maxReadings)
                .ticker(ticker).build();
    }

    @Override
    public boolean isEnabled() {
        return delegate.isEnabled();
    }

    @Override
    public VegetationSource source() {
        return delegate.source();
    }

    @Override
    public Optional<List<SatelliteScene>> findScenes(GeoPoint point, LocalDate from, LocalDate to) {
        GeoPoint key = rounded(point);
        return Optional.ofNullable(sceneLists.get(new SceneListKey(key, from, to),
                k -> delegate.findScenes(k.point(), from, to).orElse(null)));
    }

    @Override
    public Optional<PixelReading> readPixel(GeoPoint point, SatelliteScene scene) {
        GeoPoint key = rounded(point);
        return Optional.ofNullable(readings.get(new ReadingKey(key, scene.id()),
                k -> delegate.readPixel(k.point(), scene).orElse(null)));
    }

    private static GeoPoint rounded(GeoPoint point) {
        return new GeoPoint(round(point.latitude()), round(point.longitude()));
    }

    private static double round(double value) {
        return Math.round(value * ROUNDING_FACTOR) / ROUNDING_FACTOR;
    }
}
