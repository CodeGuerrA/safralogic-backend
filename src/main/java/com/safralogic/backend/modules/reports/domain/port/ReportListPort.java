package com.safralogic.backend.modules.reports.domain.port;

import java.util.List;

import com.safralogic.backend.modules.reports.domain.entity.Report;

public interface ReportListPort {

    List<Report> listByOwner(String generatedBy);
}
