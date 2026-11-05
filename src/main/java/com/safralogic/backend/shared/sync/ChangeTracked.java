package com.safralogic.backend.shared.sync;

import java.time.LocalDateTime;

/**
 * Entidade JPA com as datas de criação e alteração de que o ETag deriva. É o par persistido de
 * {@link Versioned} (que serve aos DTOs de resposta): permite {@code ifMatch.verify(repository.lockById(id))}.
 */
public interface ChangeTracked {

    LocalDateTime getCreatedAt();

    LocalDateTime getUpdatedAt();
}
