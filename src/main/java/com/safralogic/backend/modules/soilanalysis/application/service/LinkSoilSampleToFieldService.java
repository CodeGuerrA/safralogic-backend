package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Liga uma amostra do laudo ao talhão dela (EXT-09): o laboratório entrega um PDF com as
 * amostras de vários talhões. Só talhão da mesma fazenda do laudo, conferida a posse dos
 * dois. A profundidade que o laudo não traz (o do Sul imprime só o número da amostra) é
 * informada aqui; a impressa pelo laboratório nunca é trocada.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinkSoilSampleToFieldService {

    private final SoilAnalysisAccessGuard guard;
    private final SoilAnalysisLayerReviewPort layerPort;
    private final FieldModuleFacade fieldFacade;

    /** @param fieldId nulo desliga a amostra */
    public SoilAnalysisLayer execute(Long soilAnalysisId, Long layerId, Long fieldId, Integer depthFromCm,
            Integer depthToCm, String userId) {
        SoilAnalysis report = guard.requireOwnedWritable(soilAnalysisId, userId);
        SoilAnalysisLayer layer = layerPort.findById(layerId)
                .filter(found -> soilAnalysisId.equals(found.getSoilAnalysisId()))
                .orElseThrow(() -> new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_LAYER_NOT_FOUND,
                        "Camada " + layerId + " não pertence à análise " + soilAnalysisId));

        if (fieldId == null) {
            return layerPort.save(unlinked(layer));
        }
        requireSameFarm(report, fieldId, userId);
        SoilAnalysisLayer linked = withDepth(layer, depthFromCm, depthToCm).toBuilder().fieldId(fieldId).build();
        log.info("Amostra ligada ao talhão: soilAnalysisId={}, layerId={}, fieldId={}", soilAnalysisId, layerId,
                fieldId);
        return layerPort.save(linked);
    }

    private void requireSameFarm(SoilAnalysis report, Long fieldId, String userId) {
        Field target = fieldFacade.findFieldById(fieldId, userId);
        Field home = fieldFacade.findFieldById(report.getFieldId(), userId);
        if (!home.getFarmId().equals(target.getFarmId())) {
            throw invalid("O talhão " + fieldId + " é de outra fazenda: a amostra só vai para um talhão da fazenda "
                    + "do laudo");
        }
    }

    private static SoilAnalysisLayer withDepth(SoilAnalysisLayer layer, Integer from, Integer to) {
        if (from == null && to == null) {
            return layer;
        }
        if (from == null || to == null || from < 0 || to > 100 || from >= to) {
            throw invalid("Informe a camada com início e fim, de 0 a 100 cm, o início antes do fim");
        }
        if (layer.getDepthFromCm() != null && !Boolean.TRUE.equals(layer.getDepthFromLink())) {
            throw invalid("O laudo já informa a profundidade desta amostra: ela não é trocada na ligação");
        }
        return layer.toBuilder().depthFromCm(from).depthToCm(to).depthFromLink(true).build();
    }

    /** Desligar leva junto a profundidade que só existia por causa da ligação. */
    private static SoilAnalysisLayer unlinked(SoilAnalysisLayer layer) {
        SoilAnalysisLayer.SoilAnalysisLayerBuilder builder = layer.toBuilder().fieldId(null);
        if (Boolean.TRUE.equals(layer.getDepthFromLink())) {
            builder.depthFromCm(null).depthToCm(null).depthFromLink(null);
        }
        return builder.build();
    }

    private static SoilAnalysisBusinessException invalid(String message) {
        return new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_SAMPLE_LINK, message);
    }
}
