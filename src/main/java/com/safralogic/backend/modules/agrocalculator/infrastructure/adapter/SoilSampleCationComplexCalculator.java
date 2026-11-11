package com.safralogic.backend.modules.agrocalculator.infrastructure.adapter;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.soilanalysis.domain.model.CationComplex;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;
import com.safralogic.backend.modules.soilanalysis.domain.port.CationComplexCalculator;

/**
 * Entrega ao módulo de laudos as fórmulas do {@link SoilSample}, as mesmas da calculadora (Manual de
 * Métodos de Análise de Solo, Embrapa, 3. ed., 2017: S = Ca + Mg + Na + K no cap. 6.2.2 e
 * m = 100·Al/(S + Al) no cap. 7.2).
 *
 * O SoilSample exige Ca, Mg, K e H+Al e rejeita teor negativo: laudo incompleto ou lido com sinal
 * errado não é recalculável e volta vazio, em vez de derrubar a camada.
 */
@Component
public class SoilSampleCationComplexCalculator implements CationComplexCalculator {

    @Override
    public Optional<CationComplex> calculate(LayerContents contents) {
        if (contents.calcium() == null || contents.magnesium() == null
                || contents.potassium() == null || contents.potentialAcidity() == null) {
            return Optional.empty();
        }
        SoilSample sample;
        try {
            sample = new SoilSample(contents.calcium(), contents.magnesium(), contents.potassium(),
                    contents.sodium(), contents.aluminum(), contents.potentialAcidity(),
                    CationUnit.CMOLC_DM3);
        } catch (AgroCalculationBusinessException invalid) {
            return Optional.empty();
        }
        BigDecimal totalCec = sample.totalCec();
        // V% é indefinido com T zero; o SoilSample lança nesse caso.
        BigDecimal baseSaturation = totalCec.signum() == 0 ? null : sample.baseSaturation();
        return Optional.of(new CationComplex(sample.sumOfBases(), sample.effectiveCec(), totalCec,
                baseSaturation, sample.aluminumSaturation()));
    }
}
