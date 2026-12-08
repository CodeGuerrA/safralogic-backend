package com.safralogic.backend.modules.ai.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/**
 * Onde as ações propostas esperam o clique. Cada pessoa tem no máximo uma. Quem só consulta usa o
 * {@link PendingActionQuery}.
 */
public interface PendingActionPort {

    /** Guarda a ação e descarta a anterior do mesmo dono. */
    void save(PendingAction action);

    /**
     * Guarda a ação só se o dono não tiver nenhuma esperando; nunca sobrescreve uma proposta nova.
     *
     * @return se guardou
     */
    boolean saveIfAbsent(PendingAction action);

    /**
     * Retira a ação, em uma única operação atômica, se ela existe, é deste dono e é deste tipo. Quem
     * chama duas vezes (duplo clique) recebe a ação uma vez só.
     */
    Optional<PendingAction> takeIfOwner(UUID id, String ownerId, PendingActionKind kind);

    /**
     * A ação, sem retirar, se ela existe, é deste dono e é deste tipo: para conferir o que a pessoa digitou no cartão
     * antes de gastar a ação, que continua esperando se a entrada não serve.
     */
    Optional<PendingAction> findIfOwner(UUID id, String ownerId, PendingActionKind kind);
}
