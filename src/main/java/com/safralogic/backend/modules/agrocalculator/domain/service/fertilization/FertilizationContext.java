package com.safralogic.backend.modules.agrocalculator.domain.service.fertilization;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CroppingOrder;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PreviousCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropHistoryEntry;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRequest;

/** O que a tabela de adubação da região precisa, com as classes de P e K já da INT-01. */
public record FertilizationContext(BigDecimal expectedYield, AttributeInterpretation phosphorus,
        AttributeInterpretation potassium, BigDecimal clayPercent, BigDecimal totalCec,
        BigDecimal organicMatterPercent, CroppingOrder croppingOrder, PreviousCrop previousCrop,
        List<CropHistoryEntry> cropHistory) {

    public static FertilizationContext of(FertilizationRequest request) {
        return new FertilizationContext(request.expectedYield(),
                attribute(request, InterpretedAttribute.PHOSPHORUS), attribute(request, InterpretedAttribute.POTASSIUM),
                request.clayPercent(), request.totalCec(), request.organicMatterPercent(), request.croppingOrder(),
                request.previousCrop(), request.cropHistory());
    }

    /** Posição da classe de P na escala do manual (1 = a mais baixa); nula sem classe. */
    Integer phosphorusClass() {
        return position(phosphorus);
    }

    Integer potassiumClass() {
        return position(potassium);
    }

    String phosphorusMissing() {
        return "Sem classe de P nesta camada: " + reasonOf(phosphorus);
    }

    String potassiumMissing() {
        return "Sem classe de K nesta camada: " + reasonOf(potassium);
    }

    private static Integer position(AttributeInterpretation attribute) {
        return attribute != null && attribute.status() == InterpretationStatus.AVAILABLE ? attribute.position() : null;
    }

    private static String reasonOf(AttributeInterpretation attribute) {
        return attribute == null || attribute.reason() == null ? "o laudo não traz o teor." : attribute.reason();
    }

    private static AttributeInterpretation attribute(FertilizationRequest request, InterpretedAttribute attribute) {
        return request.interpretation().attributes().stream().filter(a -> a.attribute() == attribute).findFirst()
                .orElse(null);
    }
}
