package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDateTime;

/** Papel de quem marca de uma vez todos os alertas não lidos do usuário. */
public interface AllAlertsReadMarker {

    /** Marca como lidos, de uma vez, todos os não lidos do usuário; devolve quantos mudaram. */
    int markAllRead(String userId, LocalDateTime now);
}
