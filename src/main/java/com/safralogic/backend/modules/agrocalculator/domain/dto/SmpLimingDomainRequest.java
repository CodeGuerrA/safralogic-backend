package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;

public record SmpLimingDomainRequest(
        BigDecimal smpIndex,
        TargetPh targetPh,
        BigDecimal limestonePrnt,
        BigDecimal areaHectares) {
}
