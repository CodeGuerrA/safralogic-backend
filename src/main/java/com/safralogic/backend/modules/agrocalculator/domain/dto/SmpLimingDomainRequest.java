package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;

/** Entrada da calagem pelo índice SMP; application nulo = 0-20 cm em área total. */
public record SmpLimingDomainRequest(
        BigDecimal smpIndex,
        TargetPh targetPh,
        BigDecimal limestonePrnt,
        BigDecimal areaHectares,
        LimeApplication application,
        /** Matéria orgânica, %: com o Al, dá a dose dos solos pouco tamponados (opcional). */
        BigDecimal organicMatterPercent,
        /** Al trocável, na unidade do laudo (opcional). */
        BigDecimal aluminum,
        CationUnit aluminumUnit,
        /** Preço do calcário para o custo da dose da tabela; nulo sem preço. */
        ProductPrice price) {

    public SmpLimingDomainRequest(BigDecimal smpIndex, TargetPh targetPh, BigDecimal limestonePrnt,
            BigDecimal areaHectares, LimeApplication application, BigDecimal organicMatterPercent,
            BigDecimal aluminum, CationUnit aluminumUnit) {
        this(smpIndex, targetPh, limestonePrnt, areaHectares, application, organicMatterPercent, aluminum,
                aluminumUnit, null);
    }

    public SmpLimingDomainRequest(BigDecimal smpIndex, TargetPh targetPh, BigDecimal limestonePrnt,
            BigDecimal areaHectares, LimeApplication application) {
        this(smpIndex, targetPh, limestonePrnt, areaHectares, application, null, null, null);
    }

    public SmpLimingDomainRequest(BigDecimal smpIndex, TargetPh targetPh, BigDecimal limestonePrnt,
            BigDecimal areaHectares) {
        this(smpIndex, targetPh, limestonePrnt, areaHectares, null);
    }
}
