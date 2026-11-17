package com.safralogic.backend.modules.alert.domain.port;

import java.time.LocalDateTime;
import java.util.Collection;

/** Papel de quem encerra alertas cuja causa deixou de existir. */
public interface AlertResolver {

    /** Resolve os alertas de uma vez (os que já estavam resolvidos ficam como estão); devolve quantos mudaram. */
    int resolveAll(Collection<Long> alertIds, LocalDateTime now);
}
