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

import tools.jackson.databind.ObjectMapper;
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
import com.safralogic.backend.modules.soilanalysis.domain.dto.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReconciliation;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionMetricsPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionQualityPort;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReadingConverter;
import com.safralogic.backend.modules.soilanalysis.domain.dto.LayerReading;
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
    private final SoilReportPersonalTermsLoader termsLoader;

    @Value("${safralogic.ai.ocr-model:desconhecido}")
    private String ocrModel;

    /** @param userId dono do pedido (upload ou reprocessamento); segue no evento do diagnóstico */
    public void execute(Long soilAnalysisId, String userId) {
        SoilAnalysis analysis = findSoilAnalysisService.execute(soilAnalysisId);
        long startNanos = System.nanoTime();

        try {
            byte[] pdf = readPdf(analysis.getObjectKey());
            // LGPD: os nomes do talhão vão junto para a redação cobri-los antes do modelo. Se a busca falhar, o
            // catch abaixo marca FAILED e o laudo não sai: melhor reprocessar do que mandar o nome descoberto.
            PersonalDataTerms knownTerms = termsLoader.load(analysis.getFieldId(), userId);
            ExtractedSoilReport report = extractionPort.extract(pdf, knownTerms);

            List<SoilAnalysisLayer> layers = new ArrayList<>();
            for (int i = 0; i < report.layers().size(); i++) {
                layers.add(convertLayer(soilAnalysisId, report.layers().get(i), i));
            }

            // Trocar as camadas deixa o reprocessamento idempotente mesmo quando o
            // laudo muda de camadas. O domínio é imutável: muda-se por cópia.
            writer.replace(soilAnalysisId, layers, analysis.toBuilder()
                    .labName(report.labName())
                    .rawExtraction(serialize(report))
                    .extractionStatus(ExtractionStatus.EXTRACTED)
                    .extractionModel(ocrModel)
                    .promptVersion(report.promptVersion())
                    .extractedAt(BrazilDateTime.nowDateTime())
                    // Leitura nova: a revisão anterior (se houve) foi apagada junto com as camadas.
                    .reviewedBy(null)
                    .reviewedAt(null)
                    .build());

            log.info("Laudo extraído: analysisId={}, layers={}", soilAnalysisId, layers.size());
            observeReading(report.labName(), layers, Duration.ofNanos(System.nanoTime() - startNanos));
            // INT-02: com as camadas gravadas, o diagnóstico do talhão pode nascer pronto.
            eventPublisher.publishEvent(new SoilAnalysisExtractedEvent(soilAnalysisId, userId));

        } catch (Exception e) {
            // Roda em background: propagar não ajudaria ninguém e sumiria em silêncio.
            // O estado FAILED é o que a interface usa para oferecer reprocessar.
            log.error("Falha ao extrair laudo: analysisId={}", soilAnalysisId, e);
            recordExtractionFailure(soilAnalysisId);
            observe(() -> metrics.recordFailure(ocrModel, Duration.ofNanos(System.nanoTime() - startNanos)));
        }
    }

    /**
     * Anota a falha sem usar a cópia lida antes da chamada ao modelo (que demora): relê o laudo
     * e troca só o status. Laudo que já foi lido com sucesso (por outra leitura) fica como está,
     * e quem já tem camadas válidas volta a refletir isso em vez de ser rebaixado a FAILED.
     */
    private void recordExtractionFailure(Long soilAnalysisId) {
        try {
            SoilAnalysis current = findSoilAnalysisService.execute(soilAnalysisId);
            ExtractionStatus status = current.getExtractionStatus();
            if (status == ExtractionStatus.EXTRACTED || status == ExtractionStatus.REVIEWED) {
                return;
            }
            ExtractionStatus newStatus = ExtractionStatus.FAILED;
            if (!layerListPort.listBySoilAnalysisId(soilAnalysisId).isEmpty()) {
                newStatus = current.getReviewedBy() != null ? ExtractionStatus.REVIEWED : ExtractionStatus.EXTRACTED;
            }
            savePort.save(current.toBuilder().extractionStatus(newStatus).build());
        } catch (Exception e) {
            log.error("Não foi possível registrar a falha da leitura: analysisId={}", soilAnalysisId, e);
        }
    }

    /**
     * Métricas e alerta de qualidade por laboratório (EXT-10). A janela vem do banco,
     * já com esta leitura gravada, para sobreviver a reinício e deploy.
     */
    private void observeReading(String labName, List<SoilAnalysisLayer> layers, Duration duration) {
        observe(() -> metrics.recordSuccess(labName, ocrModel,
                layers.stream().map(SoilAnalysisLayer::getConsistencyStatus).toList(), duration));
        observe(() -> {
            LabDivergenceWindow window = LabDivergenceWindow.of(
                    quality.recentDivergence(labName, LabDivergenceWindow.SIZE));
            if (window.alarming()) {
                log.warn("Laboratório com leitura suspeita: lab={}, {}% das últimas {} extrações com índice "
                        + "divergente ou valor fora da faixa ({} de {}) — pode ser layout novo",
                        labName, window.ratePercent(), window.total(), window.divergent(), window.total());
            }
        });
    }

    /** Observação nunca derruba a leitura do laudo: falha aqui só vira log. */
    private static void observe(Runnable observation) {
        try {
            observation.run();
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar a observação da extração: {}", e.getMessage());
        }
    }

    private byte[] readPdf(String objectKey) throws Exception {
        try (InputStream in = getPdfService.execute(objectKey)) {
            return in.readAllBytes();
        }
    }

    private String serialize(ExtractedSoilReport report) throws Exception {
        return objectMapper.writeValueAsString(report);
    }

    private SoilAnalysisLayer convertLayer(Long analysisId, ExtractedLayer layer, int order) {
        BigDecimal calcium = toCmolc(layer.calcium(), ExchangeableCation.CALCIUM);
        BigDecimal magnesium = toCmolc(layer.magnesium(), ExchangeableCation.MAGNESIUM);
        BigDecimal potassium = toCmolc(layer.potassium(), ExchangeableCation.POTASSIUM);
        BigDecimal sodium = toCmolc(layer.sodium(), ExchangeableCation.SODIUM);
        BigDecimal aluminum = toCmolc(layer.aluminum(), ExchangeableCation.ALUMINUM);
        BigDecimal potentialAcidityCmolc = layer.potentialAcidity() == null ? null
                : converter.potentialAcidityToCmolcPerDm3(
                        layer.potentialAcidity().value(), layer.potentialAcidity().unit());

        BigDecimal clay = layer.clay() == null ? null
                : converter.clayToPercent(layer.clay().value(), layer.clay().unit());

        // Como o laudo imprime, só para o teor que ficou gravado (o descartado não sugere valor).
        Map<EditableLayerField, LayerReading> readings = new EnumMap<>(EditableLayerField.class);
        recordReading(readings, EditableLayerField.CALCIUM, layer.calcium(), calcium);
        recordReading(readings, EditableLayerField.MAGNESIUM, layer.magnesium(), magnesium);
        recordReading(readings, EditableLayerField.POTASSIUM, layer.potassium(), potassium);
        recordReading(readings, EditableLayerField.SODIUM, layer.sodium(), sodium);
        recordReading(readings, EditableLayerField.ALUMINUM, layer.aluminum(), aluminum);
        recordReading(readings, EditableLayerField.POTENTIAL_ACIDITY, layer.potentialAcidity(), potentialAcidityCmolc);
        if (clay != null) {
            readings.put(EditableLayerField.CLAY_PERCENT,
                    new LayerReading(layer.clay().value(), LayerReadingConverter.of(layer.clay().unit())));
        }

        LayerReconciliation reconciliation = reconciler.reconcile(
                new LayerContents(calcium, magnesium, potassium, sodium, aluminum, potentialAcidityCmolc),
                new DeclaredIndices(layer.declaredSumOfBases(), layer.declaredTotalCec(),
                        layer.declaredBaseSaturation(), layer.declaredAluminumSaturation()));
        List<OutOfRangeValue> outOfRange = rangeChecker.check(layer);

        return SoilAnalysisLayer.builder()
                .soilAnalysisId(analysisId)
                .rowIndex(order)
                .sampleLabel(layer.sampleLabel())
                .depthFromCm(layer.depthFromCm())
                .depthToCm(layer.depthToCm())
                .calcium(calcium)
                .magnesium(magnesium)
                .potassium(potassium)
                .sodium(sodium)
                .aluminum(aluminum)
                .potentialAcidity(potentialAcidityCmolc)
                .clayPercent(clay)
                .phWater(layer.phWater())
                .smpIndex(layer.smpIndex())
                .organicMatter(layer.organicMatter())
                .phosphorus(layer.phosphorus())
                .phosphorusMethod(layer.phosphorus() == null ? null : methodOrUnknown(layer.phosphorusMethod()))
                .potassiumMethod(layer.potassium() == null ? null : methodOrUnknown(layer.potassiumMethod()))
                .organicMatterUnit(layer.organicMatter() == null ? null : layer.organicMatterUnit())
                .phCacl2(layer.phCacl2())
                .sulfur(layer.sulfur())
                .boron(layer.boron())
                .copper(layer.copper())
                .iron(layer.iron())
                .manganese(layer.manganese())
                .zinc(layer.zinc())
                .sandPercent(toPercent(layer.sand()))
                .siltPercent(toPercent(layer.silt()))
                .pageNumber(layer.pageNumber())
                .sourceRowLabel(truncated(layer.sourceRowLabel()))
                .consistencyStatus(ConsistencyStatus.ofLayer(reconciliation.status(), !outOfRange.isEmpty()))
                .maxDivergencePct(reconciliation.maxDivergencePct())
                .indexChecks(reconciliation.checks())
                .outOfRangeValues(outOfRange)
                .readings(readings)
                // Nulos, como a camada nunca revisada era gravada: o mapa vazio do domínio viraria "{}" no banco.
                .editedFields(null)
                .originalReadings(null)
                .build();
    }

    private static void recordReading(Map<EditableLayerField, LayerReading> readings, EditableLayerField field,
            ExtractedValue rawReading, BigDecimal stored) {
        if (stored != null) {
            readings.put(field, new LayerReading(rawReading.value(), LayerReadingConverter.of(rawReading.unit())));
        }
    }

    /** O rótulo da linha cabe na coluna (200); o modelo não deveria mandar mais, mas não quebra a leitura. */
    private static String truncated(String label) {
        return label == null || label.length() <= 200 ? label : label.substring(0, 200);
    }

    /** Teor lido sem extrator vira UNKNOWN: o método nunca é presumido (EXT-07). */
    private static NutrientExtractor methodOrUnknown(NutrientExtractor method) {
        return method == null ? NutrientExtractor.UNKNOWN : method;
    }

    /** Areia e silte vão para %, como a argila (10 g/kg = 1 %). */
    private BigDecimal toPercent(ExtractedClay fraction) {
        return fraction == null ? null : converter.clayToPercent(fraction.value(), fraction.unit());
    }

    private BigDecimal toCmolc(ExtractedValue extracted, ExchangeableCation cation) {
        return extracted == null ? null : converter.toCmolcPerDm3(extracted.value(), cation, extracted.unit());
    }

}
