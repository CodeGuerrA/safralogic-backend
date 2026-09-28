package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.soilanalysis.application.service.*;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisModuleFacadeImpl implements SoilAnalysisModuleFacade {

    private final UploadSoilAnalysisService uploadService;
    private final ListSoilAnalysesByCycleService listSoilAnalysesByCycleService;
    private final FindSoilAnalysisService findService;
    private final ListSoilAnalysesService listService;
    private final DeleteSoilAnalysisService deleteService;
    private final GetSoilAnalysisPdfService getPdfService;
    private final ReextractSoilAnalysisService reextractService;
    private final ReviewSoilAnalysisLayerService reviewLayerService;
    private final ListSoilAnalysisLayersService listLayersService;
    private final LayerRangeChecker layerRangeChecker;

    @Override
    public SoilAnalysis upload(Long fieldId, MultipartFile file) {
        log.info("Facade: upload de análise de solo. fieldId={}", fieldId);
        return uploadService.execute(fieldId, file);
    }

    @Override
    public SoilAnalysis findById(Long id) {
        log.debug("Facade: buscando análise de solo. id={}", id);
        return findService.execute(id);
    }

    @Override
    public Page<SoilAnalysis> listByField(Long fieldId, Pageable pageable) {
        log.debug("Facade: listando análises de solo. fieldId={}", fieldId);
        return listService.execute(fieldId, pageable);
    }

    @Override
    public void delete(Long id) {
        log.info("Facade: excluindo análise de solo. id={}", id);
        deleteService.execute(id);
    }

    @Override
    public InputStream getPdf(String objectKey) {
        log.debug("Facade: buscando PDF. objectKey={}", objectKey);
        return getPdfService.execute(objectKey);
    }

    @Override
    public Page<SoilAnalysis> listByCycle(Long cycleId, Pageable pageable) {
        log.debug("Facade: listando análises do ciclo. cycleId={}", cycleId);
        return listSoilAnalysesByCycleService.execute(cycleId, pageable);
    }

    @Override
    public void reextract(Long id, boolean force, String userId) {
        reextractService.execute(id, force, userId);
    }

    @Override
    public SoilAnalysisLayer reviewLayer(Long id, Long layerId, Map<EditableLayerField, BigDecimal> edits,
            String userId) {
        return reviewLayerService.execute(id, layerId, edits, userId);
    }

    @Override
    public List<SoilAnalysisLayer> listLayers(Long id) {
        return listLayersService.execute(id);
    }

    @Override
    public List<ReportedRange> plausibleRanges(ReportedUnit unit) {
        return layerRangeChecker.rangesIn(unit);
    }
}
