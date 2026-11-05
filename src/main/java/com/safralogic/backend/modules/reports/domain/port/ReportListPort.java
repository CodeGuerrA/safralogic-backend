package com.safralogic.backend.modules.reports.domain.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.reports.domain.entity.Report;

public interface ReportListPort {

    List<Report> listByOwner(String generatedBy);

    /** Uma página do histórico do dono; a ordem vem do {@code pageable} (o controller fixa a total). */
    Page<Report> listByOwner(String generatedBy, Pageable pageable);
}
