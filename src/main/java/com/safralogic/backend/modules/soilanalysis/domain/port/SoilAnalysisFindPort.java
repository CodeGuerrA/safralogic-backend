package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

public interface SoilAnalysisFindPort {

    Optional<SoilAnalysis> findById(Long id);

    /** O laudo dono de um PDF, para conferir a posse antes de entregar o arquivo. */
    Optional<SoilAnalysis> findByObjectKey(String objectKey);

    /** Reenvio do app: o laudo que ESTE usuário enviou com este clientRequestId (nunca só pelo UUID). */
    Optional<SoilAnalysis> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);
}
