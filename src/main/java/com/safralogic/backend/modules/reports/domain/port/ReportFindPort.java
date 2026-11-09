package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.reports.domain.entity.Report;

/** Busca sempre pelo dono: um id de outra pessoa não é encontrado. */
public interface ReportFindPort {

    Optional<Report> findByIdAndOwner(Long id, String generatedBy);
}
