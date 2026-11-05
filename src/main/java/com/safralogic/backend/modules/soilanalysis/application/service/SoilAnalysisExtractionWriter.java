package com.safralogic.backend.modules.soilanalysis.application.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;

import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

import lombok.RequiredArgsConstructor;

/**
 * Grava o resultado de uma leitura: troca as camadas e atualiza o laudo numa
 * transação só — ou fica a leitura nova inteira, ou a antiga intacta. Fica
 * fora do ExtractSoilAnalysisService para a chamada à IA (lenta, externa) não
 * segurar uma conexão do banco aberta.
 */
@Component
@RequiredArgsConstructor
public class SoilAnalysisExtractionWriter {

    private final SoilAnalysisLayerRepository layerRepository;
    private final SoilAnalysisSavePort savePort;
    private final SyncDeletionRecorder syncDeletions;

    @Transactional
    public void replace(Long soilAnalysisId, List<SoilAnalysisLayerJpaEntity> layers, SoilAnalysis analysis) {
        List<SoilAnalysisLayerJpaEntity> previous = layerRepository.findAllBySoilAnalysisId(soilAnalysisId);
        keepSampleLinks(previous, layers);
        // A releitura apaga as camadas e cria outras com id novo: o app precisa saber que as antigas sumiram.
        syncDeletions.recordDeleted(SyncEntity.SOIL_ANALYSIS_LAYER,
                previous.stream().map(SoilAnalysisLayerJpaEntity::getId).toList());
        layerRepository.deleteAllBySoilAnalysisId(soilAnalysisId);
        // O Hibernate executa inserts antes de deletes no flush: sem isto, a linha
        // nova colide com a apagada na chave (laudo, linha).
        layerRepository.flush();
        layerRepository.saveAll(layers);
        savePort.save(analysis);
    }

    /**
     * Reler o laudo não desfaz a ligação das amostras aos talhões (EXT-09): ela segue pela
     * identificação da amostra, a mesma entre leituras do mesmo PDF. A profundidade só vem
     * junto quando foi informada na ligação e a nova leitura continua sem ela.
     */
    private static void keepSampleLinks(List<SoilAnalysisLayerJpaEntity> previous,
            List<SoilAnalysisLayerJpaEntity> reread) {
        Map<String, SoilAnalysisLayerJpaEntity> linked = previous.stream()
                .filter(layer -> layer.getSampleLabel() != null && layer.getFieldId() != null)
                .collect(Collectors.toMap(SoilAnalysisLayerJpaEntity::getSampleLabel, Function.identity(),
                        (first, second) -> first));
        for (SoilAnalysisLayerJpaEntity layer : reread) {
            SoilAnalysisLayerJpaEntity before = layer.getSampleLabel() == null ? null
                    : linked.get(layer.getSampleLabel());
            if (before == null) {
                continue;
            }
            layer.setFieldId(before.getFieldId());
            if (Boolean.TRUE.equals(before.getDepthFromLink()) && layer.getDepthFromCm() == null) {
                layer.setDepthFromCm(before.getDepthFromCm());
                layer.setDepthToCm(before.getDepthToCm());
                layer.setDepthFromLink(true);
            }
        }
    }
}
