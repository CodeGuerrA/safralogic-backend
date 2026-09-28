package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;

/** Entrada da calagem pelo índice SMP; application nulo = 0-20 cm em área total. */
public record SmpLimingDomainRequest(
        BigDecimal smpIndex,
        TargetPh targetPh,
        BigDecimal limestonePrnt,
        BigDecimal areaHectares,
        LimeApplication application) {

    public SmpLimingDomainRequest(BigDecimal smpIndex, TargetPh targetPh, BigDecimal limestonePrnt,
            BigDecimal areaHectares) {
        this(smpIndex, targetPh, limestonePrnt, areaHectares, null);
    }
}
