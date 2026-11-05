package com.safralogic.backend.shared.sync;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * ETag forte derivado de COALESCE(updated_at, created_at), em microssegundos (a precisão do
 * Postgres: o valor devolvido pelo save, ainda em nanos, e o relido do banco dão o mesmo ETag).
 * Sem @Version: os adapters reconstroem a entidade a partir do domínio, que não carrega versão.
 */
public final class ETags {

    private ETags() {
    }

    public static Optional<String> of(LocalDateTime createdAt, LocalDateTime updatedAt) {
        LocalDateTime version = updatedAt != null ? updatedAt : createdAt;
        if (version == null) {
            return Optional.empty();
        }
        LocalDateTime micros = version.truncatedTo(ChronoUnit.MICROS);
        long epochMicros = micros.toEpochSecond(ZoneOffset.UTC) * 1_000_000L + micros.getNano() / 1_000L;
        return Optional.of("\"" + epochMicros + "\"");
    }

    /**
     * Comparação forte do If-Match (RFC 9110, 13.1.1): {@code *} casa com qualquer registro existente;
     * etiqueta fraca (W/) nunca casa; a lista separada por vírgula casa se alguma for igual.
     */
    public static boolean matches(String ifMatch, String current) {
        if (ifMatch == null || current == null) {
            return false;
        }
        for (String candidate : ifMatch.split(",")) {
            String tag = candidate.trim();
            if (tag.equals("*") || tag.equals(current)) {
                return true;
            }
        }
        return false;
    }
}
