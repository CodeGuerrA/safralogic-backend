package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;

public record SmpLiming(
        BigDecimal smpIndex,
        TargetPh targetPh,
        /** Dose tabelada, antes da correção pelo PRNT (base PRNT 100%). */
        BigDecimal tabulatedDoseTons,
        BigDecimal limestonePrnt,
        BigDecimal correctionFactor,
        BigDecimal dosePerHectareTons,
        BigDecimal totalTons,
        /** Aviso de solo pouco tamponado (SMP acima de 6,3); nulo quando não se aplica. */
        String lowBufferWarning,
        AgronomicMethod method) {
}
