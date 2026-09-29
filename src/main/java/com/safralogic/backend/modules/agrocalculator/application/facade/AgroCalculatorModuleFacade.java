package com.safralogic.backend.modules.agrocalculator.application.facade;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.GypsumRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.AluminumCalciumMagnesiumLiming;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.agrocalculator.domain.model.GypsumRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimingRequirement;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

public interface AgroCalculatorModuleFacade {

    SoilFertilityIndices calculateFertilityIndices(SoilSample sample);

    CationBalance calculateCationBalance(SoilSample sample);

    LimingRequirement calculateLimingRequirement(LimingRequirementDomainRequest request);

    GypsumRequirement calculateGypsumRequirement(GypsumRequirementDomainRequest request);

    GypsumRequirement calculateBoletim100Gypsum(Boletim100GypsumDomainRequest request);

    SmpLiming calculateSmpLiming(SmpLimingDomainRequest request);

    AluminumCalciumMagnesiumLiming calculateAluminumCalciumMagnesiumLiming(
            AluminumCalciumMagnesiumLimingDomainRequest request);

    CropDefaults resolveCropDefaults(SoilRegion region, String crop);
}
