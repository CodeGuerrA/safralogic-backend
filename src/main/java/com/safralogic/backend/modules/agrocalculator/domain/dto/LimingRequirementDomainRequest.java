package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Entrada da calagem: a amostra, a saturação por bases desejada para a cultura
 * (V2), o PRNT do calcário disponível e, opcionalmente, a área a corrigir e o
 * modo de aplicação (profundidade e superfície; nulo = 0-20 cm em área total).
 */
public record LimingRequirementDomainRequest(
        SoilSample sample,
        BigDecimal targetBaseSaturation,
        BigDecimal limestonePrnt,
        BigDecimal areaHectares,
        LimeApplication application,
        /** Preço do calcário para o custo da correção; nulo sem preço. */
        ProductPrice price) {

    public LimingRequirementDomainRequest(SoilSample sample, BigDecimal targetBaseSaturation,
            BigDecimal limestonePrnt, BigDecimal areaHectares, LimeApplication application) {
        this(sample, targetBaseSaturation, limestonePrnt, areaHectares, application, null);
    }

    public LimingRequirementDomainRequest(SoilSample sample, BigDecimal targetBaseSaturation,
            BigDecimal limestonePrnt, BigDecimal areaHectares) {
        this(sample, targetBaseSaturation, limestonePrnt, areaHectares, null);
    }
}
