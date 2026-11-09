package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.reports.domain.entity.Report;

/** Reenvio do app: o pedido que ESTE usuário já fez com este clientRequestId (nunca só pelo UUID). */
public interface ReportReplayPort {

    Optional<Report> findByOwnerAndClientRequestId(String generatedBy, UUID clientRequestId);
}
