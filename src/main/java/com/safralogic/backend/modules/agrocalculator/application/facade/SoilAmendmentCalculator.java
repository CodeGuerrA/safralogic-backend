package com.safralogic.backend.modules.agrocalculator.application.facade;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

/**
 * Papel de quem calcula a calagem e o gesso de uma amostra: os três métodos de calagem, os dois de gesso e os
 * índices de fertilidade de que eles partem. Cálculo puro, sem banco nem dono; a facade do módulo a estende.
 */
public interface SoilAmendmentCalculator {

    SoilFertilityIndices calculateFertilityIndices(SoilSample sample);

    LimingRequirement calculateLimingRequirement(LimingRequirementDomainRequest request);

    SmpLiming calculateSmpLiming(SmpLimingDomainRequest request);

    AluminumCalciumMagnesiumLiming calculateAluminumCalciumMagnesiumLiming(
            AluminumCalciumMagnesiumLimingDomainRequest request);

    GypsumRequirement calculateGypsumRequirement(GypsumRequirementDomainRequest request);

    GypsumRequirement calculateBoletim100Gypsum(Boletim100GypsumDomainRequest request);
}
