package com.safralogic.backend.modules.weather.infrastructure.cache;

import java.text.Normalizer;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;

/**
 * Cache-aside do geocoding: a rotina diária de alertas consulta a mesma cidade para cada operação de cada
 * fazenda sem coordenada própria, e o provedor gratuito não precisa ouvir o mesmo pedido dezenas de vezes.
 *
 * <p>Chave: cidade e UF normalizadas (sem acento, caixa baixa). Só guarda coordenada encontrada: falha do
 * provedor ou cidade não achada (vazio) não é guardada, então a próxima consulta tenta de novo.
 *
 * <p>Sem anotação do Spring: quem monta o bean é o WeatherGeocodingCacheConfig.
 */
public class CachedGeocodingPort implements GeocodingPort {

    private final GeocodingPort delegate;
    private final Cache<String, Coordinates> cache;

    public CachedGeocodingPort(GeocodingPort delegate, Duration ttl, int maxEntries, Ticker ticker) {
        this.delegate = delegate;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .maximumSize(maxEntries)
                .ticker(ticker)
                .build();
    }

    @Override
    public Optional<Coordinates> findCoordinates(String city, String state) {
        String key = normalize(city) + "|" + normalize(state);
        return Optional.ofNullable(cache.get(key, k -> delegate.findCoordinates(city, state).orElse(null)));
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text.trim(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
