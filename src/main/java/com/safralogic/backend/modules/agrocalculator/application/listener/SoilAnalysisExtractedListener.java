package com.safralogic.backend.modules.agrocalculator.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.service.GenerateSoilDiagnosisService;
import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisExtractedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Diagnóstico automático logo depois da leitura do laudo (INT-02). Já roda na thread da
 * extração, fora da requisição; falha aqui não desfaz a leitura — o laudo continua lido e o
 * botão "Gerar diagnóstico" refaz quando o agrônomo quiser.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisExtractedListener {

    private final GenerateSoilDiagnosisService diagnosisService;

    @EventListener
    public void onSoilAnalysisExtracted(SoilAnalysisExtractedEvent event) {
        if (event.userId() == null) {
            log.warn("Laudo lido sem dono no evento: diagnóstico automático pulado. soilAnalysisId={}",
                    event.soilAnalysisId());
            return;
        }
        try {
            diagnosisService.generate(event.soilAnalysisId(), event.userId());
        } catch (RuntimeException e) {
            log.error("Diagnóstico automático falhou: soilAnalysisId={}", event.soilAnalysisId(), e);
        }
    }
}
