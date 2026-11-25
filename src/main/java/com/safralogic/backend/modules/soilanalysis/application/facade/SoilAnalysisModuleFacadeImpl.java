package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.io.InputStream;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.soilanalysis.application.service.DeleteSoilAnalysisService;
import com.safralogic.backend.modules.soilanalysis.application.service.FindSoilAnalysisLayerService;
import com.safralogic.backend.modules.soilanalysis.application.service.GetSoilAnalysisPdfService;
import com.safralogic.backend.modules.soilanalysis.application.service.LinkSoilSampleToFieldService;
import com.safralogic.backend.modules.soilanalysis.application.service.LatestSoilReportDatesService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesByCycleService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysisLayersService;
import com.safralogic.backend.modules.soilanalysis.application.service.ReextractSoilAnalysisService;
import com.safralogic.backend.modules.soilanalysis.application.service.ReviewSoilAnalysisLayerService;
import com.safralogic.backend.modules.soilanalysis.application.service.SoilAnalysisAccessGuard;
import com.safralogic.backend.modules.soilanalysis.application.service.UploadSoilAnalysisService;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Entrada do módulo de laudos. A posse (SEC-01) é conferida aqui, pelo guarda,
 * antes de qualquer serviço: outro usuário recebe "não encontrado" e nada é
 * lido, gravado ou excluído.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisModuleFacadeImpl implements SoilAnalysisModuleFacade, SoilAnalysisRecordReader {

    private final SoilAnalysisAccessGuard guard;
    private final FindSoilAnalysisLayerService findLayerService;
    private final LinkSoilSampleToFieldService linkSampleService;
    private final UploadSoilAnalysisService uploadService;
    private final ListSoilAnalysesByCycleService listSoilAnalysesByCycleService;
    private final ListSoilAnalysesService listService;
    private final DeleteSoilAnalysisService deleteService;
    private final GetSoilAnalysisPdfService getPdfService;
    private final ReextractSoilAnalysisService reextractService;
    private final ReviewSoilAnalysisLayerService reviewLayerService;
    private final ListSoilAnalysisLayersService listLayersService;
    private final LayerRangeChecker layerRangeChecker;
    private final LatestSoilReportDatesService latestReportDatesService;

    @Override
    public SoilAnalysis upload(Long fieldId, MultipartFile file, String userId) {
        return upload(fieldId, file, userId, null);
    }

    @Override
    public SoilAnalysis upload(Long fieldId, MultipartFile file, String userId, UUID clientRequestId) {
        log.info("Facade: upload de análise de solo. fieldId={}", fieldId);
        guard.requireOwnedField(fieldId, userId);
        return uploadService.execute(fieldId, file, userId, clientRequestId);
    }

    @Override
    public SoilAnalysis findById(Long id, String userId) {
        log.debug("Facade: buscando análise de solo. id={}", id);
        return guard.requireOwned(id, userId);
    }

    @Override
    public Page<SoilAnalysis> listByField(Long fieldId, Pageable pageable, String userId) {
        log.debug("Facade: listando análises de solo. fieldId={}", fieldId);
        guard.requireOwnedField(fieldId, userId);
        return listService.execute(fieldId, pageable);
    }

    @Override
    public void delete(Long id, String userId) {
        log.info("Facade: excluindo análise de solo. id={}", id);
        guard.requireOwnedWritable(id, userId);
        deleteService.execute(id);
    }

    @Override
    public InputStream getPdf(String objectKey, String userId) {
        log.debug("Facade: buscando PDF. objectKey={}", objectKey);
        guard.requireOwnedByObjectKey(objectKey, userId);
        return getPdfService.execute(objectKey);
    }

    @Override
    public Page<SoilAnalysis> listByCycle(Long cycleId, Pageable pageable, String userId) {
        log.debug("Facade: listando análises do ciclo. cycleId={}", cycleId);
        guard.requireOwnedCycle(cycleId, userId);
        return listSoilAnalysesByCycleService.execute(cycleId, pageable);
    }

    @Override
    public void reextract(Long id, boolean force, String userId) {
        reextractService.execute(id, force, userId);
    }

    @Override
    public SoilAnalysisLayer reviewLayer(Long id, Long layerId, Map<EditableLayerField, BigDecimal> edits,
            Map<EditableLayerField, LayerReadingUnit> units, String userId) {
        return reviewLayerService.execute(id, layerId, edits, units, userId);
    }

    @Override
    public List<SoilAnalysisLayer> listLayers(Long id, String userId) {
        guard.requireOwned(id, userId);
        return listLayersService.execute(id);
    }

    @Override
    public List<ReportedRange> plausibleRanges(ReportedUnit unit) {
        return layerRangeChecker.rangesIn(unit);
    }

    @Override
    public LayerWithReport findLayer(Long layerId, String userId) {
        log.debug("Facade: buscando camada de análise de solo. layerId={}", layerId);
        return findLayerService.execute(layerId, userId);
    }

    @Override
    public LayerWithReport findLayerOfReport(Long soilAnalysisId, Long layerId, String userId) {
        log.debug("Facade: buscando camada do laudo. soilAnalysisId={}, layerId={}", soilAnalysisId, layerId);
        return findLayerService.execute(soilAnalysisId, layerId, userId);
    }

    @Override
    public SoilAnalysisLayer linkSample(Long id, Long layerId, Long fieldId, Integer depthFromCm, Integer depthToCm,
            String userId) {
        return linkSampleService.execute(id, layerId, fieldId, depthFromCm, depthToCm, userId);
    }

    @Override
    public Map<Long, LocalDate> latestReportDateByField() {
        return latestReportDatesService.execute();
    }

    @Override
    public Map<Long, LocalDate> latestReportDateByField(java.util.Collection<Long> fieldIds) {
        return latestReportDatesService.execute(fieldIds);
    }
}
