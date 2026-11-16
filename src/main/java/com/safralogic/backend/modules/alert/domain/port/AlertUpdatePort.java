package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDateTime;
import java.util.Collection;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

public interface AlertUpdatePort {

    Alert update(Alert alert);

    /** Marca como lidos, de uma vez, todos os não lidos do usuário; devolve quantos mudaram. */
    int markAllRead(String userId, LocalDateTime now);

    /** Resolve os alertas de uma vez (os que já estavam resolvidos ficam como estão); devolve quantos mudaram. */
    int resolveAll(Collection<Long> alertIds, LocalDateTime now);
}
