package com.safralogic.backend.modules.soilanalysis.application.service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Lê o laudo já armazenado, normaliza os teores para as unidades canônicas e
 * grava uma linha por profundidade.
 *
 * Antes de gravar, reconfere: recalcula SB, CTC e V% a partir dos teores lidos
 * e compara com os índices que o próprio laboratório imprimiu. Divergência não
 * bloqueia a gravação — marca a camada, e quem decide é o agrônomo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExtractSoilAnalysisService {

    /**
     * Critério nosso, não norma: 5% absorve o arredondamento com que o laudo
     * imprime os índices, mas não deixa passar erro de leitura, que erra por
     * ordem de grandeza.
     */
    private static final BigDecimal TOLERANCIA_RELATIVA = new BigDecimal("0.05");

    private static final BigDecimal G_KG_TO_PERCENT = new BigDecimal("0.1");
    private static final MathContext PRECISAO = MathContext.DECIMAL64;

    private final SoilReportExtractionPort extractionPort;
    private final SoilAnalysisLayerRepository layerRepository;
    private final FindSoilAnalysisService findSoilAnalysisService;
    private final GetSoilAnalysisPdfService getPdfService;
    private final SoilAnalysisSavePort savePort;
    private final CationConcentrationConverter converter;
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

        Reconferencia reconferencia = reconferir(
                calcio, magnesio, potassio, sodio, aluminio, acidezPotencial, camada);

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
                .consistencyStatus(reconferencia.status())
                .maxDivergencePct(reconferencia.maiorDivergenciaPct())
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

    /**
     * Só reconfere quando dá para montar a amostra: o SoilSample exige Ca, Mg, K
     * e H+Al, e deixá-lo validar um laudo incompleto derrubaria a camada inteira.
     */
    private Reconferencia reconferir(BigDecimal calcio, BigDecimal magnesio, BigDecimal potassio,
            BigDecimal sodio, BigDecimal aluminio, BigDecimal acidezPotencial, ExtractedLayer camada) {

        boolean temTeores = calcio != null && magnesio != null && potassio != null
                && acidezPotencial != null;
        boolean temDeclarados = camada.declaredSumOfBases() != null
                || camada.declaredTotalCec() != null
                || camada.declaredBaseSaturation() != null;

        if (!temTeores || !temDeclarados) {
            return new Reconferencia(ConsistencyStatus.NOT_POSSIBLE, null);
        }

        try {
            // Precisão PLENA de propósito: o SoilFertilityIndicesCalculator arredonda
            // V% para 1 casa e SB/CTC para 2, do mesmo jeito que o laboratório imprime.
            // Comparar arredondado contra arredondado zerava a divergência sempre e
            // fazia a métrica não informar nada. Aqui usa-se o SoilSample cru.
            SoilSample amostra = new SoilSample(
                    calcio, magnesio, potassio, sodio, aluminio, acidezPotencial,
                    CationUnit.CMOLC_DM3);

            BigDecimal maior = maiorDivergencia(amostra, camada);
            ConsistencyStatus status = maior.compareTo(TOLERANCIA_RELATIVA) > 0
                    ? ConsistencyStatus.DIVERGENT
                    : ConsistencyStatus.OK;
            return new Reconferencia(status, maior.multiply(new BigDecimal("100")));

        } catch (RuntimeException e) {
            log.warn("Não foi possível reconferir a camada: {}", e.getMessage());
            return new Reconferencia(ConsistencyStatus.NOT_POSSIBLE, null);
        }
    }

    private BigDecimal maiorDivergencia(SoilSample amostra, ExtractedLayer camada) {
        BigDecimal maior = BigDecimal.ZERO;
        maior = maior.max(divergencia(amostra.sumOfBases(), camada.declaredSumOfBases()));
        maior = maior.max(divergencia(amostra.totalCec(), camada.declaredTotalCec()));
        maior = maior.max(divergencia(amostra.baseSaturation(), camada.declaredBaseSaturation()));
        return maior;
    }

    private BigDecimal divergencia(BigDecimal calculado, BigDecimal declarado) {
        if (calculado == null || declarado == null || declarado.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return calculado.subtract(declarado).abs().divide(declarado.abs(), PRECISAO)
                .setScale(6, RoundingMode.HALF_EVEN);
    }

    private record Reconferencia(ConsistencyStatus status, BigDecimal maiorDivergenciaPct) {
    }
}
