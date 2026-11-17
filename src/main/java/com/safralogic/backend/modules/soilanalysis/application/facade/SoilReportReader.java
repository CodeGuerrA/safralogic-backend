package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilLayerSample;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilReportSummary;

/** Papel de quem só lê os laudos de solo e as camadas deles (hoje, a granulometria do ZARC); confere o dono. */
public interface SoilReportReader {

    Page<SoilReportSummary> listByField(Long fieldId, Pageable pageable, String userId);

    Page<SoilReportSummary> listByCycle(Long cycleId, Pageable pageable, String userId);

    List<SoilLayerSample> listLayers(Long id, String userId);
}
