package com.safralogic.backend.modules.agrocalculator.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocumentAssembler;
import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.FertilizationRecommender;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilInterpretationService;

/**
 * Registra os serviços de domínio do módulo. O domínio é Java puro, sem anotação do Spring; quem monta
 * os beans é a infraestrutura do próprio módulo.
 *
 * O SoilCalculationDocumentAssembler é da camada de aplicação e também não leva anotação; fica aqui
 * pelo mesmo motivo.
 */
@Configuration
public class AgroCalculatorDomainConfig {

    @Bean
    public SoilFertilityIndicesCalculator soilFertilityIndicesCalculator() {
        return new SoilFertilityIndicesCalculator();
    }

    @Bean
    public FertilizationRecommender fertilizationRecommender() {
        return new FertilizationRecommender();
    }

    @Bean
    public CationBalanceCalculator cationBalanceCalculator() {
        return new CationBalanceCalculator();
    }

    @Bean
    public LimingRequirementCalculator limingRequirementCalculator() {
        return new LimingRequirementCalculator();
    }

    @Bean
    public GypsumRequirementCalculator gypsumRequirementCalculator() {
        return new GypsumRequirementCalculator();
    }

    @Bean
    public Boletim100GypsumCalculator boletim100GypsumCalculator() {
        return new Boletim100GypsumCalculator();
    }

    @Bean
    public SmpLimingCalculator smpLimingCalculator() {
        return new SmpLimingCalculator();
    }

    @Bean
    public AluminumCalciumMagnesiumLimingCalculator aluminumCalciumMagnesiumLimingCalculator() {
        return new AluminumCalciumMagnesiumLimingCalculator();
    }

    @Bean
    public CropDefaultsResolver cropDefaultsResolver() {
        return new CropDefaultsResolver();
    }

    @Bean
    public SoilInterpretationService soilInterpretationService(SoilFertilityIndicesCalculator indicesCalculator) {
        return new SoilInterpretationService(indicesCalculator);
    }

    @Bean
    public SoilCalculationDocumentAssembler soilCalculationDocumentAssembler() {
        return new SoilCalculationDocumentAssembler();
    }
}
