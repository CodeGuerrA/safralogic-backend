package com.safralogic.backend.modules.soilanalysis.application.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;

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

    @Transactional
    public void replace(Long soilAnalysisId, List<SoilAnalysisLayerJpaEntity> layers, SoilAnalysis analysis) {
        layerRepository.deleteAllBySoilAnalysisId(soilAnalysisId);
        // O Hibernate executa inserts antes de deletes no flush: sem isto, a linha
        // nova colide com a apagada na chave (laudo, linha).
        layerRepository.flush();
        layerRepository.saveAll(layers);
        savePort.save(analysis);
    }
}
