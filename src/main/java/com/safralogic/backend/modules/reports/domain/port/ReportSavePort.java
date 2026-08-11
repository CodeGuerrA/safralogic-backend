package com.safralogic.backend.modules.reports.domain.port;

import com.safralogic.backend.modules.reports.domain.entity.Report;

public interface ReportSavePort {

    Report save(Report report);
}
