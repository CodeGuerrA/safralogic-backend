package com.safralogic.backend.modules.soilanalysis.application.service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.EnumMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedClay;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedLayer;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedValue;
import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisExtractedEvent;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.model.DeclaredIndices;
import com.safralogic.backend.modules.soilanalysis.domain.model.LabDivergenceWindow;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReconciliation;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionMetricsPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionQualityPort;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReadingConverter;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerListPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReconciler;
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
 *
 * Também confere cada valor contra a faixa plausível (LayerRangeChecker), que
 * pega unidade trocada e vírgula perdida mesmo quando o laudo não imprime
 * índice nenhum. Fora da faixa marca OUT_OF_RANGE e, do mesmo jeito, não
 * bloqueia a gravação.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExtractSoilAnalysisService {

    private final SoilReportExtractionPort extractionPort;
    private final SoilAnalysisExtractionWriter writer;
    private final FindSoilAnalysisService findSoilAnalysisService;
    private final GetSoilAnalysisPdfService getPdfService;
    private final SoilAnalysisSavePort savePort;
    private final CationConcentrationConverter converter;
    private final LayerReconciler reconciler;
    private final LayerRangeChecker rangeChecker;
    private final ObjectMapper objectMapper;
    private final ExtractionMetricsPort metrics;
    private final ExtractionQualityPort quality;
    private final ApplicationEventPublisher eventPublisher;
    private final SoilAnalysisLayerListPort layerListPort;

    @Value("${safralogic.ai.ocr-model:desconhecido}")
    private String ocrModel;

    /** @param userId dono do pedido (upload ou reprocessamento); segue no evento do diagnóstico */
    public void execute(Long soilAnalysisId, String userId) {
        SoilAnalysis analise = findSoilAnalysisService.execute(soilAnalysisId);
        long inicio = System.nanoTime();

        try {
            byte[] pdf = lerPdf(analise.getObjectKey());
            ExtractedSoilReport laudo = extractionPort.extract(pdf);

            List<SoilAnalysisLayer> camadas = new ArrayList<>();
            for (int i = 0; i < laudo.layers().size(); i++) {
                camadas.add(converterCamada(soilAnalysisId, laudo.layers().get(i), i));
            }

            // Trocar as camadas deixa o reprocessamento idempotente mesmo quando o
            // laudo muda de camadas. O domínio é imutável: muda-se por cópia.
            writer.replace(soilAnalysisId, camadas, analise.toBuilder()
                    .labName(laudo.labName())
                    .rawExtraction(serializar(laudo))
                    .extractionStatus(ExtractionStatus.EXTRACTED)
                    .extractionModel(ocrModel)
                    .promptVersion(laudo.promptVersion())
                    .extractedAt(BrazilDateTime.nowDateTime())
                    // Leitura nova: a revisão anterior (se houve) foi apagada junto com as camadas.
                    .reviewedBy(null)
                    .reviewedAt(null)
                    .build());

            log.info("Laudo extraído: analiseId={}, camadas={}", soilAnalysisId, camadas.size());
            observarLeitura(laudo.labName(), camadas, Duration.ofNanos(System.nanoTime() - inicio));
            // INT-02: com as camadas gravadas, o diagnóstico do talhão pode nascer pronto.
            eventPublisher.publishEvent(new SoilAnalysisExtractedEvent(soilAnalysisId, userId));

        } catch (Exception e) {
            // Roda em background: propagar não ajudaria ninguém e sumiria em silêncio.
            // O estado FAILED é o que a interface usa para oferecer reprocessar.
            log.error("Falha ao extrair laudo: analiseId={}", soilAnalysisId, e);
            registrarFalha(soilAnalysisId);
            observar(() -> metrics.recordFailure(ocrModel, Duration.ofNanos(System.nanoTime() - inicio)));
        }
    }

    /**
     * Anota a falha sem usar a cópia lida antes da chamada ao modelo (que demora): relê o laudo
     * e troca só o status. Laudo que já foi lido com sucesso (por outra leitura) fica como está,
     * e quem já tem camadas válidas volta a refletir isso em vez de ser rebaixado a FAILED.
     */
    private void registrarFalha(Long soilAnalysisId) {
        try {
            SoilAnalysis atual = findSoilAnalysisService.execute(soilAnalysisId);
            ExtractionStatus status = atual.getExtractionStatus();
            if (status == ExtractionStatus.EXTRACTED || status == ExtractionStatus.REVIEWED) {
                return;
            }
            ExtractionStatus novo = ExtractionStatus.FAILED;
            if (!layerListPort.listBySoilAnalysisId(soilAnalysisId).isEmpty()) {
                novo = atual.getReviewedBy() != null ? ExtractionStatus.REVIEWED : ExtractionStatus.EXTRACTED;
            }
            savePort.save(atual.toBuilder().extractionStatus(novo).build());
        } catch (Exception e) {
            log.error("Não foi possível registrar a falha da leitura: analiseId={}", soilAnalysisId, e);
        }
    }

    /**
     * Métricas e alerta de qualidade por laboratório (EXT-10). A janela vem do banco,
     * já com esta leitura gravada, para sobreviver a reinício e deploy.
     */
    private void observarLeitura(String labName, List<SoilAnalysisLayer> camadas, Duration duracao) {
        observar(() -> metrics.recordSuccess(labName, ocrModel,
                camadas.stream().map(SoilAnalysisLayer::getConsistencyStatus).toList(), duracao));
        observar(() -> {
            LabDivergenceWindow janela = LabDivergenceWindow.of(
                    quality.recentDivergence(labName, LabDivergenceWindow.SIZE));
            if (janela.alarming()) {
                log.warn("Laboratório com leitura suspeita: lab={}, {}% das últimas {} extrações com índice "
                        + "divergente ou valor fora da faixa ({} de {}) — pode ser layout novo",
                        labName, janela.ratePercent(), janela.total(), janela.divergent(), janela.total());
            }
        });
    }

    /** Observação nunca derruba a leitura do laudo: falha aqui só vira log. */
    private static void observar(Runnable observacao) {
        try {
            observacao.run();
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar a observação da extração: {}", e.getMessage());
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

    private SoilAnalysisLayer converterCamada(Long analiseId, ExtractedLayer camada, int ordem) {
        BigDecimal calcio = emCmolc(camada.calcium(), ExchangeableCation.CALCIUM);
        BigDecimal magnesio = emCmolc(camada.magnesium(), ExchangeableCation.MAGNESIUM);
        BigDecimal potassio = emCmolc(camada.potassium(), ExchangeableCation.POTASSIUM);
        BigDecimal sodio = emCmolc(camada.sodium(), ExchangeableCation.SODIUM);
        BigDecimal aluminio = emCmolc(camada.aluminum(), ExchangeableCation.ALUMINUM);
        BigDecimal acidezPotencial = camada.potentialAcidity() == null ? null
                : converter.potentialAcidityToCmolcPerDm3(
                        camada.potentialAcidity().value(), camada.potentialAcidity().unit());

        BigDecimal argila = camada.clay() == null ? null
                : converter.clayToPercent(camada.clay().value(), camada.clay().unit());

        // Como o laudo imprime, só para o teor que ficou gravado (o descartado não sugere valor).
        Map<EditableLayerField, LayerReading> leituras = new EnumMap<>(EditableLayerField.class);
        registrarLeitura(leituras, EditableLayerField.CALCIUM, camada.calcium(), calcio);
        registrarLeitura(leituras, EditableLayerField.MAGNESIUM, camada.magnesium(), magnesio);
        registrarLeitura(leituras, EditableLayerField.POTASSIUM, camada.potassium(), potassio);
        registrarLeitura(leituras, EditableLayerField.SODIUM, camada.sodium(), sodio);
        registrarLeitura(leituras, EditableLayerField.ALUMINUM, camada.aluminum(), aluminio);
        registrarLeitura(leituras, EditableLayerField.POTENTIAL_ACIDITY, camada.potentialAcidity(), acidezPotencial);
        if (argila != null) {
            leituras.put(EditableLayerField.CLAY_PERCENT,
                    new LayerReading(camada.clay().value(), LayerReadingConverter.of(camada.clay().unit())));
        }

        LayerReconciliation reconciliation = reconciler.reconcile(
                new LayerContents(calcio, magnesio, potassio, sodio, aluminio, acidezPotencial),
                new DeclaredIndices(camada.declaredSumOfBases(), camada.declaredTotalCec(),
                        camada.declaredBaseSaturation(), camada.declaredAluminumSaturation()));
        List<OutOfRangeValue> foraDaFaixa = rangeChecker.check(camada);

        return SoilAnalysisLayer.builder()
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
                .clayPercent(argila)
                .phWater(camada.phWater())
                .smpIndex(camada.smpIndex())
                .organicMatter(camada.organicMatter())
                .phosphorus(camada.phosphorus())
                .phosphorusMethod(camada.phosphorus() == null ? null : methodOrUnknown(camada.phosphorusMethod()))
                .potassiumMethod(camada.potassium() == null ? null : methodOrUnknown(camada.potassiumMethod()))
                .organicMatterUnit(camada.organicMatter() == null ? null : camada.organicMatterUnit())
                .phCacl2(camada.phCacl2())
                .sulfur(camada.sulfur())
                .boron(camada.boron())
                .copper(camada.copper())
                .iron(camada.iron())
                .manganese(camada.manganese())
                .zinc(camada.zinc())
                .sandPercent(emPorcentagem(camada.sand()))
                .siltPercent(emPorcentagem(camada.silt()))
                .pageNumber(camada.pageNumber())
                .sourceRowLabel(truncado(camada.sourceRowLabel()))
                .consistencyStatus(ConsistencyStatus.ofLayer(reconciliation.status(), !foraDaFaixa.isEmpty()))
                .maxDivergencePct(reconciliation.maxDivergencePct())
                .indexChecks(reconciliation.checks())
                .outOfRangeValues(foraDaFaixa)
                .readings(leituras)
                // Nulos, como a camada nunca revisada era gravada: o mapa vazio do domínio viraria "{}" no banco.
                .editedFields(null)
                .originalReadings(null)
                .build();
    }

    private static void registrarLeitura(Map<EditableLayerField, LayerReading> leituras, EditableLayerField campo,
            ExtractedValue lido, BigDecimal gravado) {
        if (gravado != null) {
            leituras.put(campo, new LayerReading(lido.value(), LayerReadingConverter.of(lido.unit())));
        }
    }

    /** O rótulo da linha cabe na coluna (200); o modelo não deveria mandar mais, mas não quebra a leitura. */
    private static String truncado(String rotulo) {
        return rotulo == null || rotulo.length() <= 200 ? rotulo : rotulo.substring(0, 200);
    }

    /** Teor lido sem extrator vira UNKNOWN: o método nunca é presumido (EXT-07). */
    private static NutrientExtractor methodOrUnknown(NutrientExtractor method) {
        return method == null ? NutrientExtractor.UNKNOWN : method;
    }

    /** Areia e silte vão para %, como a argila (10 g/kg = 1 %). */
    private BigDecimal emPorcentagem(ExtractedClay fracao) {
        return fracao == null ? null : converter.clayToPercent(fracao.value(), fracao.unit());
    }

    private BigDecimal emCmolc(ExtractedValue valor, ExchangeableCation cation) {
        return valor == null ? null : converter.toCmolcPerDm3(valor.value(), cation, valor.unit());
    }

}
