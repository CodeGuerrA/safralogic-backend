package com.safralogic.backend.modules.user.domain.port.persistence;

import java.time.Instant;
import java.util.Optional;

/**
 * Pedido de limpeza remota de aparelho perdido (decisão D3 do estudo offline). Fica numa tabela
 * própria: a linha do usuário é reconstruída a partir do domínio a cada gravação e apagaria a marca.
 */
public interface RemoteWipePort {

    /** Grava (ou renova) o pedido do usuário; o mais recente é o que vale. */
    void request(String keycloakId, Instant requestedAt);

    /** O último pedido do usuário, se houver. */
    Optional<Instant> latestRequest(String keycloakId);
}
