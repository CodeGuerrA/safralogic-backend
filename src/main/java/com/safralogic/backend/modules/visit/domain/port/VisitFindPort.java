package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import java.util.List;

public interface VisitFindPort {
    Optional<Visit> findById(Long id);
    boolean existsOpenByCycleId(Long cycleId);

    /** Visita ativa que este usuário criou com este identificador de envio; nunca a de outro usuário. */
    Optional<Visit> findByUsuarioIdAndClientRequestId(String usuarioId, UUID clientRequestId);

    /** Visitas cuja lista de fotos menciona a chave (candidatas: a chave exata é conferida por quem chama). */
    List<Visit> findAllWithPhoto(String objectKey);
}
