package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface SoilAnalysisListPort {

    PageResult<SoilAnalysis> listByCycle(Long cycleId, PageQuery pageQuery);

    List<SoilAnalysis> listByCycle(Long cycleId);

    /**
     * Para cada talhão com laudo lido, o dia do laudo mais recente (envio do PDF): o do próprio talhão ou o
     * de um laudo com amostra ligada a ele. Laudo que a leitura não concluiu não conta.
     */
    Map<Long, LocalDate> latestReportDateByField();

    /** Como {@link #latestReportDateByField()}, só dos talhões dados; o filtro é no banco. */
    Map<Long, LocalDate> latestReportDateByField(java.util.Collection<Long> fieldIds);

    /** Os laudos do ciclo mais os que têm alguma amostra ligada ao talhão (EXT-09). */
    PageResult<SoilAnalysis> listByCycleOrLinkedField(Long cycleId, Long fieldId, PageQuery pageQuery);
}
