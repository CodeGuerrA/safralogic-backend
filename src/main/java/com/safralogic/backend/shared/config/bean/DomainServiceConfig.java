package com.safralogic.backend.shared.config.bean;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.agrocalculator.domain.service.AluminumCalciumMagnesiumLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.Boletim100GypsumCalculator;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocumentAssembler;
import com.safralogic.backend.modules.agrocalculator.domain.service.CationBalanceCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.CropDefaultsResolver;
import com.safralogic.backend.modules.agrocalculator.domain.service.FertilizationRecommender;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.soilanalysis.domain.port.CationComplexCalculator;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReconciler;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReviewer;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SmpLimingCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilInterpretationService;
import com.safralogic.backend.modules.cycle.domain.service.GenerateCycleName;
import com.safralogic.backend.modules.user.domain.service.NameNormalizer;
import com.safralogic.backend.modules.user.domain.service.UsernameGenerator;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReadingConverter;

@Configuration
public class DomainServiceConfig {

    @Bean
    public UsernameGenerator usernameGenerator() {
        return new UsernameGenerator();
    }

    @Bean
    public NameNormalizer nameNormalizer() {
        return new NameNormalizer();
    }

    @Bean
    public GenerateCycleName generateCycleName() {
        return new GenerateCycleName();
    }

    @Bean
    public SoilFertilityIndicesCalculator soilFertilityIndicesCalculator() {
        return new SoilFertilityIndicesCalculator();
    }

    @Bean
    public FertilizationRecommender fertilizationRecommender() {
        return new FertilizationRecommender();
    }

    @Bean
    public SoilInterpretationService soilInterpretationService(SoilFertilityIndicesCalculator indicesCalculator) {
        return new SoilInterpretationService(indicesCalculator);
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
    public SoilCalculationDocumentAssembler soilCalculationDocumentAssembler() {
        return new SoilCalculationDocumentAssembler();
    }

    @Bean
    public CationConcentrationConverter cationConcentrationConverter() {
        return new CationConcentrationConverter();
    }

    @Bean
    public LayerReadingConverter layerReadingConverter(CationConcentrationConverter converter) {
        return new LayerReadingConverter(converter);
    }

    @Bean
    public LayerReconciler layerReconciler(CationComplexCalculator cationComplexCalculator) {
        return new LayerReconciler(cationComplexCalculator);
    }

    @Bean
    public LayerRangeChecker layerRangeChecker(CationConcentrationConverter converter) {
        return new LayerRangeChecker(converter);
    }

    @Bean
    public LayerReviewer layerReviewer(LayerReconciler reconciler, LayerRangeChecker rangeChecker) {
        return new LayerReviewer(reconciler, rangeChecker);
    }
}
