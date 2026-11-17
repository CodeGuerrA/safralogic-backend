package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDateTime;

/** Papel de quem marca um alerta do usuário como lido. */
public interface AlertReadMarker {

    /**
     * Marca um alerta do usuário como lido com um UPDATE só da coluna (sem regravar a linha inteira, para não
     * pisar numa resolução que a rotina fez no meio). Só muda o que ainda não foi lido; devolve 0 ou 1.
     */
    int markRead(Long alertId, String userId, LocalDateTime now);
}
