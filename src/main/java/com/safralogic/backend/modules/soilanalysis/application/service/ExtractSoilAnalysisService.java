package com.safralogic.backend.modules.soilanalysis.application.service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.model.DeclaredIndices;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReconciliation;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReconciler;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Lê o laudo já armazenado, normaliza os teores para as unidades canônicas e
 * grava uma linha por profundidade.
 *
 * Antes de gravar, reconfere cada índice que o laboratório imprimiu (SB, T, V%
 * e m%) contra o recalculado a partir dos teores lidos — a regra mora no
 * LayerReconciler. Divergência não bloqueia a gravação: marca a camada e
 * aponta qual índice está suspeito, e quem decide é o agrônomo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExtractSoilAnalysisService {

    private static final BigDecimal G_KG_TO_PERCENT = new BigDecimal("0.1");

    private final SoilReportExtractionPort extractionPort;
    private final SoilAnalysisLayerRepository layerRepository;
    private final FindSoilAnalysisService findSoilAnalysisService;
    private final GetSoilAnalysisPdfService getPdfService;
    private final SoilAnalysisSavePort savePort;
    private final CationConcentrationConverter converter;
    private final LayerReconciler reconciler;
    private final ObjectMapper objectMapper;

    @Value("${safralogic.ai.ocr-model:desconhecido}")
    private String ocrModel;

    public void execute(Long soilAnalysisId) {
        SoilAnalysis analise = findSoilAnalysisService.execute(soilAnalysisId);

        try {
            byte[] pdf = lerPdf(analise.getObjectKey());
            ExtractedSoilReport laudo = extractionPort.extract(pdf);

            List<SoilAnalysisLayerJpaEntity> camadas = new ArrayList<>();
            for (int i = 0; i < laudo.layers().size(); i++) {
                camadas.add(converterCamada(soilAnalysisId, laudo.layers().get(i), i));
            }

            // A constraint de profundidade já barra duplicata; apagar antes deixa o
            // reprocessamento idempotente mesmo quando o laudo muda de camadas.
            layerRepository.deleteAllBySoilAnalysisId(soilAnalysisId);
            layerRepository.saveAll(camadas);

            // O domínio é imutável (@Builder(toBuilder = true), sem @Setter):
            // muda-se por cópia, não por mutação.
            savePort.save(analise.toBuilder()
                    .labName(laudo.labName())
                    .rawExtraction(serializar(laudo))
                    .extractionStatus(ExtractionStatus.EXTRACTED)
                    .extractionModel(ocrModel)
                    .extractedAt(BrazilDateTime.nowDateTime())
                    .build());

            log.info("Laudo extraído: analiseId={}, camadas={}", soilAnalysisId, camadas.size());

        } catch (Exception e) {
            // Roda em background: propagar não ajudaria ninguém e sumiria em silêncio.
            // O estado FAILED é o que a interface usa para oferecer reprocessar.
            log.error("Falha ao extrair laudo: analiseId={}", soilAnalysisId, e);
            savePort.save(analise.toBuilder()
                    .extractionStatus(ExtractionStatus.FAILED)
                    .build());
        }
    }

    private byte[] lerPdf(String objectKey) throws Exception {
        try (InputStream in = getPdfService.execute(objectKey)) {
            return in.readAllBytes();
        }
    }

    private String serializar(ExtractedSoilReport laudo) throws Exception {
        return objectMapper.writeValueAsString(laudo);
    }

    private SoilAnalysisLayerJpaEntity converterCamada(Long analiseId, ExtractedLayer camada, int ordem) {
        BigDecimal calcio = emCmolc(camada.calcium(), ExchangeableCation.CALCIUM);
        BigDecimal magnesio = emCmolc(camada.magnesium(), ExchangeableCation.MAGNESIUM);
        BigDecimal potassio = emCmolc(camada.potassium(), ExchangeableCation.POTASSIUM);
        BigDecimal sodio = emCmolc(camada.sodium(), ExchangeableCation.SODIUM);
        BigDecimal aluminio = emCmolc(camada.aluminum(), ExchangeableCation.ALUMINUM);
        BigDecimal acidezPotencial = camada.potentialAcidity() == null ? null
                : converter.potentialAcidityToCmolcPerDm3(
                        camada.potentialAcidity().value(), camada.potentialAcidity().unit());

        LayerReconciliation reconciliation = reconciler.reconcile(
                new LayerContents(calcio, magnesio, potassio, sodio, aluminio, acidezPotencial),
                new DeclaredIndices(camada.declaredSumOfBases(), camada.declaredTotalCec(),
                        camada.declaredBaseSaturation(), camada.declaredAluminumSaturation()));

        return SoilAnalysisLayerJpaEntity.builder()
                .soilAnalysisId(analiseId)
                .rowIndex(ordem)
                .sampleLabel(camada.sampleLabel())
                .depthFromCm(camada.depthFromCm())
                .depthToCm(camada.depthToCm())
                .calcium(calcio)
                .magnesium(magnesio)
                .potassium(potassio)
                .sodium(sodio)
                .aluminum(aluminio)
                .potentialAcidity(acidezPotencial)
                .clayPercent(emPercent(camada.clay()))
                .phWater(camada.phWater())
                .smpIndex(camada.smpIndex())
                .organicMatter(camada.organicMatter())
                .phosphorus(camada.phosphorus())
                .consistencyStatus(reconciliation.status())
                .maxDivergencePct(reconciliation.maxDivergencePct())
                .indexChecks(reconciliation.checks())
                .build();
    }

    private BigDecimal emCmolc(ExtractedValue valor, ExchangeableCation cation) {
        return valor == null ? null : converter.toCmolcPerDm3(valor.value(), cation, valor.unit());
    }

    private BigDecimal emPercent(ExtractedClay argila) {
        if (argila == null || argila.value() == null) {
            return null;
        }
        return argila.unit() == ClayReportedUnit.G_KG
                ? argila.value().multiply(G_KG_TO_PERCENT)
                : argila.value();
    }

}
