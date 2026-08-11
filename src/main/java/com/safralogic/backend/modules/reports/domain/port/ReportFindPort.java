package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.reports.domain.entity.Report;

public interface ReportFindPort {

    Optional<Report> findByIdAndOwner(Long id, String generatedBy);
}
