package com.safralogic.backend.modules.zarc.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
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
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;

import lombok.RequiredArgsConstructor;

/**
 * A granulometria do talhão a partir do laudo de solo mais recente que tenha argila: média ponderada pela
 * espessura das camadas. Duas profundidades, porque as normas diferem (Comunicado do MAPA de 22/05/2023, p. 2):
 * argila, silte e areia de 0 a 40 cm para a classe AD (IN SPA/MAPA nº 1/2022, art. 3º) e a argila de 0 a 50 cm para
 * os tipos 1 a 3 (IN SPA/MAPA nº 2/2021).
 *
 * Laudo da safra ativa primeiro; sem ele, o da safra mais recente do talhão, porque a textura do solo não muda
 * de uma safra para outra. Só as {@value #MAX_CYCLES} safras mais recentes entram na busca: talhão com muitas safras
 * antigas sem argila no laudo não vira dezenas de consultas a cada avaliação. A posse do talhão é conferida pelas
 * facades.
 */
@Service
@RequiredArgsConstructor
public class FieldSoilTextureResolver {

    private static final int AD_DEPTH_CM = 40;
    private static final int TYPE_DEPTH_CM = 50;
    private static final int MAX_CYCLES = 5;
    /** Os mais recentes primeiro: sem ordem, a página de 5 traz laudos quaisquer, e o recente pode ficar de fora. */
    private static final Pageable RECENT_REPORTS = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"));

    private final SoilReportReader soilReports;
    private final FieldCyclesLister cyclesLister;

    public Optional<SoilTexture> resolve(Long fieldId, String userId) {
        Optional<SoilTexture> fromActive = firstTexture(fieldId,
                soilReports.listByField(fieldId, RECENT_REPORTS, userId).getContent(),
                userId);
        if (fromActive.isPresent()) {
            return fromActive;
        }
        return cyclesLister.listCyclesByField(fieldId, userId).stream()
                .sorted(Comparator.comparing(CycleSummary::startDate, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .reversed())
                .limit(MAX_CYCLES)
                .map(cycle -> soilReports
                        .listByCycle(cycle.cycleId(), RECENT_REPORTS, userId).getContent())
                .map(reports -> firstTexture(fieldId, reports, userId))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<SoilTexture> firstTexture(Long fieldId, List<SoilReportSummary> reports, String userId) {
        return reports.stream()
                .map(report -> textureOf(fieldId, report, userId))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<SoilTexture> textureOf(Long fieldId, SoilReportSummary report, String userId) {
        List<SoilLayerSample> layers = soilReports.listLayers(report.reportId(), userId);
        boolean multiSample = layers.size() > 1 && layers.stream().anyMatch(layer -> layer.depthFromCm() == null);
        List<SoilLayerSample> ofField = layers.stream()
                .filter(layer -> fieldId.equals(sampleField(report, layer, multiSample)))
                .toList();

        BigDecimal clay = weightedMean(ofField, SoilLayerSample::clayPercent, AD_DEPTH_CM);
        BigDecimal clayTo50cm = weightedMean(ofField, SoilLayerSample::clayPercent, TYPE_DEPTH_CM);
        if (clay == null && clayTo50cm == null) {
            return Optional.empty();
        }
        return Optional.of(new SoilTexture(clay, weightedMean(ofField, SoilLayerSample::siltPercent, AD_DEPTH_CM),
                weightedMean(ofField, SoilLayerSample::sandPercent, AD_DEPTH_CM), clayTo50cm));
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
