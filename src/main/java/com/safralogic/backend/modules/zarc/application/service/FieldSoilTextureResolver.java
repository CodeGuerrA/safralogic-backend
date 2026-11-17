package com.safralogic.backend.modules.zarc.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.facade.FieldCyclesLister;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSummary;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilReportReader;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilLayerSample;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilReportSummary;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.ReportSource;
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;
import com.safralogic.backend.modules.zarc.domain.service.SoilGroupClassifier;

import lombok.RequiredArgsConstructor;

/**
 * A granulometria do talhão, de laudos que podem ser diferentes: média ponderada pela espessura das camadas. Duas
 * profundidades, porque as normas diferem (Comunicado do MAPA de 22/05/2023, p. 2): argila, silte e areia de 0 a
 * 40 cm para a classe AD (IN SPA/MAPA nº 1/2022, art. 3º) e a argila de 0 a 50 cm para os tipos 1 a 3 (IN SPA/MAPA
 * nº 2/2021).
 *
 * A análise química de rotina traz só a argila; areia e silte vêm da granulometria, feita uma vez porque a textura
 * não muda. Por isso cada sistema olha o laudo mais recente que tem o que ele pede: a classe AD vem do mais recente
 * cujas amostras do talhão trazem as três frações de 0 a 40 cm, somando 100% (3 pontos de folga, a regra do
 * {@link SoilGroupClassifier}); os tipos vêm do mais recente com argila. As frações nunca se misturam entre laudos.
 *
 * "Mais recente" é pela data impressa no laudo; sem ela, pelo dia do envio, porque o PDF de uma análise antiga
 * enviado hoje não é o laudo mais novo. Entram os laudos da safra ativa e os das {@value #MAX_CYCLES} safras mais
 * recentes, no máximo {@value #MAX_REPORTS_PER_LIST} (os enviados por último) de cada lista, para o talhão com
 * muitas safras não virar dezenas de consultas a cada avaliação; as camadas só são abertas até achar as duas peças.
 * A posse do talhão é conferida pelas facades.
 */
@Service
@RequiredArgsConstructor
public class FieldSoilTextureResolver {

    private static final int AD_DEPTH_CM = 40;
    private static final int TYPE_DEPTH_CM = 50;
    private static final int MAX_CYCLES = 5;
    private static final int MAX_REPORTS_PER_LIST = 10;
    /** Os enviados por último primeiro: sem ordem, a página traz laudos quaisquer, e o recente pode ficar de fora. */
    private static final Pageable RECENT_REPORTS = PageRequest.of(0, MAX_REPORTS_PER_LIST,
            Sort.by(Sort.Direction.DESC, "createdAt"));
    /** Do laudo mais novo ao mais antigo: pela data do laudo, depois pela do envio; sem data nenhuma, por último. */
    private static final Comparator<SoilReportSummary> NEWEST_FIRST = Comparator
            .comparing(SoilReportSummary::effectiveDate, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(SoilReportSummary::uploadedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(SoilReportSummary::reportId, Comparator.reverseOrder());

    private final SoilReportReader soilReports;
    private final FieldCyclesLister cyclesLister;

    public Optional<SoilTexture> resolve(Long fieldId, String userId) {
        Findings findings = new Findings();
        for (SoilReportSummary report : candidateReports(fieldId, userId)) {
            findings.read(report, layersOfField(fieldId, report, userId));
            if (findings.isComplete()) {
                break;
            }
        }
        return findings.toTexture();
    }

    /** Os laudos da safra ativa e das safras recentes, sem repetir o que está nas duas listas, do mais novo ao mais antigo. */
    private List<SoilReportSummary> candidateReports(Long fieldId, String userId) {
        Map<Long, SoilReportSummary> byId = new LinkedHashMap<>();
        soilReports.listByField(fieldId, RECENT_REPORTS, userId).getContent()
                .forEach(report -> byId.putIfAbsent(report.reportId(), report));
        cyclesLister.listCyclesByField(fieldId, userId).stream()
                .sorted(Comparator.comparing(CycleSummary::startDate, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .reversed())
                .limit(MAX_CYCLES)
                .forEach(cycle -> soilReports.listByCycle(cycle.cycleId(), RECENT_REPORTS, userId).getContent()
                        .forEach(report -> byId.putIfAbsent(report.reportId(), report)));
        return byId.values().stream().sorted(NEWEST_FIRST).toList();
    }

    private List<SoilLayerSample> layersOfField(Long fieldId, SoilReportSummary report, String userId) {
        List<SoilLayerSample> layers = soilReports.listLayers(report.reportId(), userId);
        boolean multiSample = layers.size() > 1 && layers.stream().anyMatch(layer -> layer.depthFromCm() == null);
        return layers.stream()
                .filter(layer -> fieldId.equals(sampleField(report, layer, multiSample)))
                .toList();
    }

    /**
     * O que a busca já achou, laudo a laudo (do mais novo ao mais antigo): a argila dos tipos do primeiro laudo que a
     * tem e as três frações do primeiro que as tem inteiras e coerentes. Cada peça guarda o laudo de onde veio.
     */
    private static final class Findings {

        private SoilReportSummary clayReport;
        private BigDecimal clayTo50cm;
        /** A argila de 0 a 40 cm do laudo da argila: o que sobra para a mensagem "faltam silte e areia". */
        private BigDecimal clayTo40cm;
        private SoilReportSummary fractionsReport;
        private Fractions fractions;

        void read(SoilReportSummary report, List<SoilLayerSample> ofField) {
            if (clayReport == null) {
                BigDecimal to50 = weightedMean(ofField, SoilLayerSample::clayPercent, TYPE_DEPTH_CM);
                BigDecimal to40 = weightedMean(ofField, SoilLayerSample::clayPercent, AD_DEPTH_CM);
                if (to50 != null || to40 != null) {
                    clayReport = report;
                    clayTo50cm = to50;
                    clayTo40cm = to40;
                }
            }
            if (fractions == null) {
                Optional<Fractions> found = completeFractions(ofField);
                if (found.isPresent()) {
                    fractionsReport = report;
                    fractions = found.get();
                }
            }
        }

        boolean isComplete() {
            return clayReport != null && fractions != null;
        }

        Optional<SoilTexture> toTexture() {
            if (clayReport == null) {
                return Optional.empty();
            }
            ReportSource claySource = sourceOf(clayReport);
            if (fractions == null) {
                return Optional.of(new SoilTexture(clayTo40cm, null, null, clayTo50cm, null, claySource));
            }
            return Optional.of(new SoilTexture(fractions.clay(), fractions.silt(), fractions.sand(), clayTo50cm,
                    sourceOf(fractionsReport), claySource));
        }

        private static ReportSource sourceOf(SoilReportSummary report) {
            return new ReportSource(report.reportId(), report.fileName(), report.reportDate());
        }

        /**
         * As três frações de 0 a 40 cm, só quando toda amostra dessa faixa as traz e fecha 100%: uma camada sem silte
         * ou fora da soma tira o laudo inteiro da classe AD, em vez de a média ser feita com o que sobrou.
         */
        private static Optional<Fractions> completeFractions(List<SoilLayerSample> ofField) {
            List<SoilLayerSample> within = ofField.stream().filter(layer -> thicknessWithin(layer, AD_DEPTH_CM) > 0)
                    .toList();
            boolean usable = !within.isEmpty() && within.stream().allMatch(layer -> layer.clayPercent() != null
                    && layer.siltPercent() != null && layer.sandPercent() != null
                    && SoilGroupClassifier.fractionsSumToHundred(layer.sandPercent(), layer.siltPercent(),
                            layer.clayPercent()));
            if (!usable) {
                return Optional.empty();
            }
            return Optional.of(new Fractions(weightedMean(within, SoilLayerSample::clayPercent, AD_DEPTH_CM),
                    weightedMean(within, SoilLayerSample::siltPercent, AD_DEPTH_CM),
                    weightedMean(within, SoilLayerSample::sandPercent, AD_DEPTH_CM)));
        }
    }

    private record Fractions(BigDecimal clay, BigDecimal silt, BigDecimal sand) {
    }

    /** O talhão da amostra: o ligado na revisão; sem ligação, o do laudo, salvo laudo de várias amostras. */
    private static Long sampleField(SoilReportSummary report, SoilLayerSample layer, boolean multiSample) {
        if (layer.fieldId() != null) {
            return layer.fieldId();
        }
        return multiSample ? null : report.fieldId();
    }

    /** Média das camadas que têm o valor, pesada pela espessura dentro de 0 a {@code depthCm}; amostra sem profundidade pesa 1. */
    private static BigDecimal weightedMean(List<SoilLayerSample> layers,
            Function<SoilLayerSample, BigDecimal> value, int depthCm) {
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (SoilLayerSample layer : layers) {
            BigDecimal reading = value.apply(layer);
            int weight = thicknessWithin(layer, depthCm);
            if (reading == null || weight <= 0) {
                continue;
            }
            weightedSum = weightedSum.add(reading.multiply(BigDecimal.valueOf(weight)));
            totalWeight = totalWeight.add(BigDecimal.valueOf(weight));
        }
        return totalWeight.signum() == 0 ? null : weightedSum.divide(totalWeight, 2, RoundingMode.HALF_UP);
    }

    private static int thicknessWithin(SoilLayerSample layer, int depthCm) {
        if (layer.depthFromCm() == null || layer.depthToCm() == null) {
            return 1;
        }
        return Math.min(layer.depthToCm(), depthCm) - Math.max(layer.depthFromCm(), 0);
    }
}
