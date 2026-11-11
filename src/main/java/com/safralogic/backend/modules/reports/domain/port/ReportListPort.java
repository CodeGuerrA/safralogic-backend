package com.safralogic.backend.modules.reports.domain.port;

import java.util.List;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface ReportListPort {

    List<Report> listByOwner(String generatedBy);

    /** Uma página do histórico do dono; a ordem vem do {@code pageQuery} (o controller fixa a total). */
    PageResult<Report> listByOwner(String generatedBy, PageQuery pageQuery);
}
