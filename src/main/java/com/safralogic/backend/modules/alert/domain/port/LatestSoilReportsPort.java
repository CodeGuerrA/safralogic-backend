package com.safralogic.backend.modules.alert.domain.port;

import java.util.List;

import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;

/** O laudo de solo mais recente de cada talhão que tem laudo, com o dono. */
public interface LatestSoilReportsPort {

    List<SoilReportRef> findLatestReports();

    /** Como acima, só dos talhões do usuário (filtro no banco). */
    List<SoilReportRef> findLatestReports(String userId);
}
