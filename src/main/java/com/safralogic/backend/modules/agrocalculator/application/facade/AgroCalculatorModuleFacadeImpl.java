package com.safralogic.backend.modules.agrocalculator.application.facade;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.domain.dto.AluminumCalciumMagnesiumLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.dto.Boletim100GypsumDomainRequest;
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
import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Não há service de aplicação entre a facade e os calculadores porque não há o
 * que orquestrar: o cálculo é puro, sem banco, sem I/O e sem transação.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgroCalculatorModuleFacadeImpl implements AgroCalculatorModuleFacade {

    private final SoilFertilityIndicesCalculator soilFertilityIndicesCalculator;
    private final CationBalanceCalculator cationBalanceCalculator;
    private final SmpLimingCalculator smpLimingCalculator;
    private final LimingRequirementCalculator limingRequirementCalculator;
    private final GypsumRequirementCalculator gypsumRequirementCalculator;
    private final Boletim100GypsumCalculator boletim100GypsumCalculator;
    private final AluminumCalciumMagnesiumLimingCalculator aluminumCalciumMagnesiumLimingCalculator;
    private final CropDefaultsResolver cropDefaultsResolver;

    @Override
    public SoilFertilityIndices calculateFertilityIndices(SoilSample sample) {
        SoilFertilityIndices indices = soilFertilityIndicesCalculator.calculate(sample);
        log.info("Facade: índices do complexo sortivo calculados. V={}%, m={}%",
                indices.baseSaturation(), indices.aluminumSaturation());
        return indices;
    }

    @Override
    public CationBalance calculateCationBalance(SoilSample sample) {
        CationBalance balance = cationBalanceCalculator.calculate(sample);
        log.info("Facade: balanço de cátions calculado. Ca/Mg={}, Ca={}%, Mg={}%, K={}%",
                balance.calciumMagnesiumRatio().value(), balance.calciumSaturation().value(),
                balance.magnesiumSaturation().value(), balance.potassiumSaturation().value());
        return balance;
    }

    @Override
    public LimingRequirement calculateLimingRequirement(LimingRequirementDomainRequest request) {
        LimingRequirement requirement = limingRequirementCalculator.calculate(request);
        log.info("Facade: calagem calculada. dose={} t/ha, V1={}%, V2={}%",
                requirement.dosePerHectareTons(), requirement.currentBaseSaturation(),
                requirement.targetBaseSaturation());
        return requirement;
    }

    @Override
    public GypsumRequirement calculateGypsumRequirement(GypsumRequirementDomainRequest request) {
        GypsumRequirement requirement = gypsumRequirementCalculator.calculate(request);
        log.info("Facade: gessagem calculada. dose={} kg/ha, indicação={}",
                requirement.dosePerHectareKg(), requirement.recommendation());
        return requirement;
    }

    @Override
    public GypsumRequirement calculateBoletim100Gypsum(Boletim100GypsumDomainRequest request) {
        GypsumRequirement requirement = boletim100GypsumCalculator.calculate(request);
        log.info("Facade: gessagem pelo Boletim 100 calculada. dose={} kg/ha, indicação={}",
                requirement.dosePerHectareKg(), requirement.recommendation());
        return requirement;
    }

    @Override
    public SmpLiming calculateSmpLiming(SmpLimingDomainRequest request) {
        return smpLimingCalculator.calculate(request);
    }

    @Override
    public AluminumCalciumMagnesiumLiming calculateAluminumCalciumMagnesiumLiming(
            AluminumCalciumMagnesiumLimingDomainRequest request) {
        AluminumCalciumMagnesiumLiming liming = aluminumCalciumMagnesiumLimingCalculator.calculate(request);
        log.info("Facade: calagem pelo Al e Ca+Mg calculada. dose={} t/ha, NC={} t/ha",
                liming.dosePerHectareTons(), liming.requirementTons());
        return liming;
    }

    @Override
    public CropDefaults resolveCropDefaults(SoilRegion region, String crop) {
        return cropDefaultsResolver.resolve(region, crop);
    }
}
