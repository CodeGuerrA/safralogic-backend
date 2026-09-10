package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Entrada da calagem: a amostra, a saturação por bases desejada para a cultura
 * (V2), o PRNT do calcário disponível e, opcionalmente, a área a corrigir.
 */
public record LimingRequirementDomainRequest(
        SoilSample sample,
        BigDecimal targetBaseSaturation,
        BigDecimal limestonePrnt,
        BigDecimal areaHectares) {
}
