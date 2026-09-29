package com.safralogic.backend.modules.agrocalculator.application.facade;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

public interface AgroCalculatorModuleFacade {

    SoilFertilityIndices calculateFertilityIndices(SoilSample sample);

    CationBalance calculateCationBalance(SoilSample sample);

    LimingRequirement calculateLimingRequirement(LimingRequirementDomainRequest request);

    GypsumRequirement calculateGypsumRequirement(GypsumRequirementDomainRequest request);

    SmpLiming calculateSmpLiming(SmpLimingDomainRequest request);

    AluminumCalciumMagnesiumLiming calculateAluminumCalciumMagnesiumLiming(
            AluminumCalciumMagnesiumLimingDomainRequest request);
}
