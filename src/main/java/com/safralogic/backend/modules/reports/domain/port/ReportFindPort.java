package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.reports.domain.entity.Report;

public interface ReportFindPort {

    Optional<Report> findByIdAndOwner(Long id, String generatedBy);

    /** Reenvio do app: o relatório que ESTE usuário gerou com este clientRequestId (nunca só pelo UUID). */
    Optional<Report> findByOwnerAndClientRequestId(String generatedBy, UUID clientRequestId);
}
