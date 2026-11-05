package com.safralogic.backend.shared.sync;

import java.time.LocalDateTime;

/**
 * Resposta de API com versão observável: o ETag sai de COALESCE(updatedAt, createdAt). Os DTOs em
 * record já têm os acessores {@code createdAt()} e {@code updatedAt()}; basta declarar a interface.
 */
public interface Versioned {

    LocalDateTime createdAt();

    LocalDateTime updatedAt();
}
