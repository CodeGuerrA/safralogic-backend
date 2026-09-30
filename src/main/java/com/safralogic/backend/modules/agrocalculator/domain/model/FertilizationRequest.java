package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

/**
 * O que a adubação precisa: as classes da camada (INT-01), a cultura e a produtividade esperada
 * e, quando o manual pede, o cultivo depois da análise, a cultura antecedente e o histórico.
 * organicMatterPercent é a MO já em % (nula se o laudo não traz).
 */
public record FertilizationRequest(
        SoilRegion region,
        FieldCrop crop,
        BigDecimal expectedYield,
        SoilInterpretation interpretation,
        BigDecimal clayPercent,
        BigDecimal totalCec,
        BigDecimal organicMatterPercent,
        CroppingOrder croppingOrder,
        PreviousCrop previousCrop,
        List<CropHistoryEntry> cropHistory) {

    public FertilizationRequest {
        cropHistory = cropHistory == null ? List.of() : List.copyOf(cropHistory);
    }
}
