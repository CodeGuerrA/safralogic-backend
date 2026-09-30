package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;
import com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.CerradoFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.FertilizationContext;
import com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.MinasGeraisFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.RegionalFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.SaoPauloFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.service.fertilization.SouthFertilization;

/**
 * Adubação NPK de soja e milho pelo manual da região (INT-03), a partir das classes de P e K da
 * camada (INT-01). O que falta para uma dose — classe, produtividade, cultura antecedente — sai
 * como dose sem valor com o motivo, nunca como número chutado.
 */
public class FertilizationRecommender {

    private static final Map<SoilRegion, RegionalFertilization> REGIONS = Map.of(
            SoilRegion.SOUTH, new SouthFertilization(),
            SoilRegion.CERRADO, new CerradoFertilization(),
            SoilRegion.MINAS_GERAIS, new MinasGeraisFertilization(),
            SoilRegion.SAO_PAULO, new SaoPauloFertilization());

    public FertilizationRecommendation recommend(FertilizationRequest request) {
        String manual = request.interpretation().manual();
        RegionalFertilization regional = REGIONS.get(request.region());
        if (regional == null) {
            return unavailable(request, manual, "A UF da fazenda não é de uma região com manual na calculadora.");
        }
        if (request.crop() != FieldCrop.SOYBEAN && request.crop() != FieldCrop.CORN) {
            return unavailable(request, manual, "A recomendação de adubação cobre soja e milho: a cultura do talhão "
                    + (request.crop() == null ? "não é conhecida." : "é " + request.crop().getLabel() + "."));
        }
        if (request.expectedYield() == null || request.expectedYield().signum() <= 0) {
            return unavailable(request, manual, "Informe a produtividade esperada: as doses dos manuais dependem dela.");
        }
        List<String> assumptions = new ArrayList<>();
        FertilizationContext context = FertilizationContext.of(request);
        List<NutrientDose> doses = request.crop() == FieldCrop.SOYBEAN
                ? regional.soybean(context, assumptions)
                : regional.corn(context, assumptions);
        return new FertilizationRecommendation(request.region(), manual, request.crop(), doses,
                assumptions.stream().distinct().toList());
    }

    private static FertilizationRecommendation unavailable(FertilizationRequest request, String manual,
            String reason) {
        return new FertilizationRecommendation(request.region(), manual, request.crop(),
                List.of(NutrientDose.none(Nutrient.P2O5, "—", reason)), List.of());
    }
}
