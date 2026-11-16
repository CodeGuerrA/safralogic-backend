package com.safralogic.backend.modules.soilanalysis.application.facade;

import java.time.LocalDate;
import java.util.UUID;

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
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;

/**
 * Entrada do módulo de laudos. Tudo o que recebe um id recebe também o usuário do
 * token e confere a posse do talhão antes de agir (SEC-01).
 */
public interface SoilAnalysisModuleFacade {

    SoilAnalysis upload(Long fieldId, MultipartFile file, String userId);

    /**
     * Upload do app, com identificador de envio: o reenvio devolve o laudo da primeira vez, sem subir o
     * arquivo de novo nem disparar outra leitura por IA. A posse do talhão é conferida antes.
     */
    SoilAnalysis upload(Long fieldId, MultipartFile file, String userId, UUID clientRequestId);

    SoilAnalysis findById(Long id, String userId);

    Page<SoilAnalysis> listByField(Long fieldId, Pageable pageable, String userId);

    Page<SoilAnalysis> listByCycle(Long cycleId, Pageable pageable, String userId);

    void delete(Long id, String userId);

    InputStream getPdf(String objectKey, String userId);

    void reextract(Long id, boolean force, String userId);

    SoilAnalysisLayer reviewLayer(Long id, Long layerId, Map<EditableLayerField, BigDecimal> edits,
            Map<EditableLayerField, LayerReadingUnit> units, String userId);

    List<SoilAnalysisLayer> listLayers(Long id, String userId);

    /** Liga uma amostra do laudo ao talhão dela, da mesma fazenda (EXT-09); fieldId nulo desliga. */
    SoilAnalysisLayer linkSample(Long id, Long layerId, Long fieldId, Integer depthFromCm, Integer depthToCm,
            String userId);

    /** A camada com o laudo dela, conferida a posse: a origem dos teores de um cálculo. */
    LayerWithReport findLayer(Long layerId, String userId);

    /** Como {@link #findLayer}, exigindo que a camada seja do laudo dado (senão, como não encontrada). */
    LayerWithReport findLayerOfReport(Long soilAnalysisId, Long layerId, String userId);

    /**
     * Rotina do sistema (alertas): o dia do laudo lido mais recente de cada talhão que tem laudo. Sem usuário,
     * porque não é requisição de pessoa; quem chama cruza com o dono do talhão.
     */
    Map<Long, LocalDate> latestReportDateByField();

    /** Alertas, na leitura: como acima, só dos talhões dados (quem chama passa os do usuário). */
    Map<Long, LocalDate> latestReportDateByField(java.util.Collection<Long> fieldIds);

    /** Tabela de referência, sem dado de ninguém: não há posse a conferir. */
    List<ReportedRange> plausibleRanges(ReportedUnit unit);
}
