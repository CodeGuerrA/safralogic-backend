package com.safralogic.backend.modules.agrocalculator.application.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.application.service.InterpretSoilLayerService.LayerAnalysis;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropHistoryEntry;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.service.FertilizationRecommender;
import com.safralogic.backend.modules.agrocalculator.domain.service.OrganicMatterConversion;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

import lombok.RequiredArgsConstructor;

/**
 * Adubação de soja ou milho de uma camada do laudo (INT-03): as classes da INT-01, a cultura do
 * talhão da amostra, a argila, a CTC e a MO da camada, e o que o agrônomo informa (produtividade
 * esperada, cultivo depois da análise, cultura antecedente e histórico).
 */
@Service
@RequiredArgsConstructor
public class RecommendFertilizationService {

    private final InterpretSoilLayerService interpretService;
    private final FertilizationRecommender recommender;

    /** O que o agrônomo informa; só a produtividade é sempre necessária. */
    public record Input(BigDecimal expectedYield, CroppingOrder croppingOrder, PreviousCrop previousCrop,
            List<CropHistoryEntry> cropHistory) {
    }

    @Transactional(readOnly = true)
    public FertilizationRecommendation recommend(Long soilAnalysisId, Long layerId, Input input, String userId) {
        LayerAnalysis analysis = interpretService.analyze(soilAnalysisId, layerId, userId);
        SoilAnalysisLayer layer = analysis.layer();
        List<String> assumptions = new ArrayList<>();
        FieldCrop crop = FieldCrop.match(analysis.crop()).orElse(null);
        // Só o N do milho usa a MO; converter para a soja poria uma premissa que não pesa na dose.
        BigDecimal organicMatterPercent = crop != FieldCrop.CORN || layer.getOrganicMatter() == null
                || layer.getOrganicMatterUnit() == null
                ? null
                : OrganicMatterConversion.convert(layer.getOrganicMatter(),
                        SoilAnalysisEnumMapping.organicMatterUnit(layer.getOrganicMatterUnit()), InterpretationUnit.PERCENT,
                        assumptions);
        FertilizationRecommendation recommendation = recommender.recommend(new FertilizationRequest(analysis.region(),
                crop, input.expectedYield(), analysis.interpretation(),
                layer.getClayPercent(), totalCec(layer), organicMatterPercent, input.croppingOrder(),
                input.previousCrop(), input.cropHistory()));
        if (assumptions.isEmpty()) {
            return recommendation;
        }
        List<String> all = new ArrayList<>(recommendation.assumptions());
        all.addAll(assumptions);
        return new FertilizationRecommendation(recommendation.region(), recommendation.manual(), recommendation.crop(),
                recommendation.doses(), all);
    }

    /** CTC a pH 7 (T) da camada, para a corretiva de K do Cerrado; nula quando falta teor. */
    private static BigDecimal totalCec(SoilAnalysisLayer layer) {
        if (layer.getCalcium() == null || layer.getMagnesium() == null || layer.getPotassium() == null
                || layer.getPotentialAcidity() == null) {
            return null;
        }
        return new SoilSample(layer.getCalcium(), layer.getMagnesium(), layer.getPotassium(), layer.getSodium(),
                layer.getAluminum(), layer.getPotentialAcidity(), CationUnit.CMOLC_DM3).totalCec();
    }
}
