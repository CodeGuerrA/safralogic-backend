package com.safralogic.backend.modules.soilanalysis.application.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerListPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReplacePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;

import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

import lombok.RequiredArgsConstructor;

/**
 * Grava o resultado de uma leitura: troca as camadas e atualiza o laudo numa
 * transação só — ou fica a leitura nova inteira, ou a antiga intacta. Fica
 * fora do ExtractSoilAnalysisService para a chamada à IA (lenta, externa) não
 * segurar uma conexão do banco aberta. Só fala com ports; o JPA fica no adapter.
 */
@Component
@RequiredArgsConstructor
public class SoilAnalysisExtractionWriter {

    private final SoilAnalysisLayerListPort layerListPort;
    private final SoilAnalysisLayerReplacePort layerReplacePort;
    private final SoilAnalysisSavePort savePort;
    private final SyncDeletionRecorder syncDeletions;

    @Transactional
    public void replace(Long soilAnalysisId, List<SoilAnalysisLayer> layers, SoilAnalysis analysis) {
        List<SoilAnalysisLayer> previous = layerListPort.listBySoilAnalysisId(soilAnalysisId);
        List<SoilAnalysisLayer> reread = keepSampleLinks(previous, layers);
        // A releitura apaga as camadas e cria outras com id novo: o app precisa saber que as antigas sumiram.
        syncDeletions.recordDeleted(SyncEntity.SOIL_ANALYSIS_LAYER,
                previous.stream().map(SoilAnalysisLayer::getId).toList());
        layerReplacePort.replaceAll(soilAnalysisId, reread);
        savePort.save(analysis);
    }

    /**
     * Reler o laudo não desfaz a ligação das amostras aos talhões (EXT-09): ela segue pela
     * identificação da amostra, a mesma entre leituras do mesmo PDF. A profundidade só vem
     * junto quando foi informada na ligação e a nova leitura continua sem ela.
     */
    private static List<SoilAnalysisLayer> keepSampleLinks(List<SoilAnalysisLayer> previous,
            List<SoilAnalysisLayer> reread) {
        Map<String, SoilAnalysisLayer> linked = previous.stream()
                .filter(layer -> layer.getSampleLabel() != null && layer.getFieldId() != null)
                .collect(Collectors.toMap(SoilAnalysisLayer::getSampleLabel, Function.identity(),
                        (first, second) -> first));
        return reread.stream().map(layer -> withLinkOf(layer, linked.get(layer.getSampleLabel()))).toList();
    }

    private static SoilAnalysisLayer withLinkOf(SoilAnalysisLayer layer, SoilAnalysisLayer before) {
        if (layer.getSampleLabel() == null || before == null) {
            return layer;
        }
        SoilAnalysisLayer.SoilAnalysisLayerBuilder linked = layer.toBuilder().fieldId(before.getFieldId());
        if (Boolean.TRUE.equals(before.getDepthFromLink()) && layer.getDepthFromCm() == null) {
            linked.depthFromCm(before.getDepthFromCm()).depthToCm(before.getDepthToCm()).depthFromLink(true);
        }
        return linked.build();
    }
}
