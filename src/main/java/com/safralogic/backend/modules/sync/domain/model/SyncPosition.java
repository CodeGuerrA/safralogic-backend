package com.safralogic.backend.modules.sync.domain.model;

import java.time.LocalDateTime;

/** Ponto do feed: a data da última alteração e o id, que desempata linhas gravadas no mesmo instante. */
public record SyncPosition(LocalDateTime changedAt, long id) {
}
