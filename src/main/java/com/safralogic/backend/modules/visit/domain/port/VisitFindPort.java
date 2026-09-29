package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import java.util.List;

public interface VisitFindPort {
    Optional<Visit> findById(Long id);
    boolean existsOpenByCycleId(Long cycleId);

    /** Visitas cuja lista de fotos menciona a chave (candidatas: a chave exata é conferida por quem chama). */
    List<Visit> findAllWithPhoto(String objectKey);
}
