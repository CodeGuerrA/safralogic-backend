package com.safralogic.backend.modules.ai.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.ai.domain.enums.PendingActionKind;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/** Onde as ações propostas esperam o clique. Cada pessoa tem no máximo uma. */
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

    /** Se o dono tem uma ação esperando o clique. */
    boolean hasPendingFor(String ownerId);
}
