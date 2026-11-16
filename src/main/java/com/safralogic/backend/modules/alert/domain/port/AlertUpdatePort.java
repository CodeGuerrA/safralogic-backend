package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDateTime;
import java.util.Collection;


public interface AlertUpdatePort {

    /**
     * Marca um alerta do usuário como lido com um UPDATE só da coluna (sem regravar a linha inteira, para não
     * pisar numa resolução que a rotina fez no meio). Só muda o que ainda não foi lido; devolve 0 ou 1.
     */
    int markRead(Long alertId, String userId, LocalDateTime now);

    /** Marca como lidos, de uma vez, todos os não lidos do usuário; devolve quantos mudaram. */
    int markAllRead(String userId, LocalDateTime now);

    /** Resolve os alertas de uma vez (os que já estavam resolvidos ficam como estão); devolve quantos mudaram. */
    int resolveAll(Collection<Long> alertIds, LocalDateTime now);
}
