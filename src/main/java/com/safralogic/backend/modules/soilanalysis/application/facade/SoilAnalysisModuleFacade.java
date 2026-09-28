package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;

public interface SoilAnalysisModuleFacade {

    SoilAnalysis upload(Long fieldId, MultipartFile file);

    SoilAnalysis findById(Long id);

    Page<SoilAnalysis> listByField(Long fieldId, Pageable pageable);
    Page<SoilAnalysis> listByCycle(Long cycleId, Pageable pageable);

    void delete(Long id);

    InputStream getPdf(String objectKey);

    void reextract(Long id, boolean force, String userId);

    SoilAnalysisLayer reviewLayer(Long id, Long layerId, Map<EditableLayerField, BigDecimal> edits, String userId);

    List<SoilAnalysisLayer> listLayers(Long id);

    List<ReportedRange> plausibleRanges(ReportedUnit unit);
}
