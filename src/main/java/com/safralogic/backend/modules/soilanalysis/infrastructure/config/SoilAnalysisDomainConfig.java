package com.safralogic.backend.modules.soilanalysis.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.soilanalysis.domain.port.CationComplexCalculator;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReadingConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReconciler;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReviewer;

/**
 * Registra os serviços de domínio do módulo. O domínio é Java puro, sem anotação do Spring; quem monta
 * os beans é a infraestrutura do próprio módulo.
 *
 * O LayerReconciler recebe o CationComplexCalculator pela porta do laudo; quem a implementa é a
 * calculadora (SoilSampleCationComplexCalculator), que o Spring injeta aqui.
 */
@Configuration
public class SoilAnalysisDomainConfig {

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
