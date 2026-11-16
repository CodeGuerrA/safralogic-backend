package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleFindPort {
    Optional<Cycle> findById(Long id);
    Optional<Cycle> findActiveByFieldId(Long fieldId);

    /**
     * Há safra em andamento? Trava da exclusão: talhão, fazenda e produtor com safra ativa não se excluem.
     * Não confere dono: quem chama já conferiu a posse do que está excluindo.
     */
    boolean existsActiveByFieldId(Long fieldId);

    boolean existsActiveByFarmId(Long farmId);

    boolean existsActiveByProducerId(Long producerId);

    /** Reenvio do app: a safra que este usuário criou com este clientRequestId. */
    Optional<Cycle> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
