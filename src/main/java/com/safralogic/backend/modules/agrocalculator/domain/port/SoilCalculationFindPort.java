package com.safralogic.backend.modules.agrocalculator.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

public interface SoilCalculationFindPort {

    Optional<SoilCalculation> findById(Long id);

    /** Reenvio do app: o cálculo que ESTE usuário gravou com este clientRequestId (nunca só pelo UUID). */
    Optional<SoilCalculation> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
