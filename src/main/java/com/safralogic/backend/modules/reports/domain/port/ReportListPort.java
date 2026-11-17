package com.safralogic.backend.modules.reports.domain.port;

import java.util.List;

import com.safralogic.backend.modules.reports.domain.dto.ReportSearchCriteria;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface ReportListPort {

    List<Report> listByOwner(String generatedBy);

    /**
     * Uma página do histórico do dono; a ordem vem do {@code pageQuery} (o controller fixa a total). Com
     * {@code criteria}, só os relatórios que casam: nome do arquivo ou um dos ids de talhão ou de safra, sem
     * diferenciar maiúsculas nem acentos. Nulo é sem filtro. A busca só acrescenta condição: o dono continua
     * sendo o filtro da consulta.
     */
    PageResult<Report> listByOwner(String generatedBy, ReportSearchCriteria criteria, PageQuery pageQuery);
}
