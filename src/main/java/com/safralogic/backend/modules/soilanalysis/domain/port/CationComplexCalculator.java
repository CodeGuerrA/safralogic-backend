package com.safralogic.backend.modules.soilanalysis.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.soilanalysis.domain.model.CationComplex;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerContents;

/**
 * Fórmulas do complexo sortivo (SB, T, V%, m%) de que a conferência do laudo precisa. A fonte única
 * delas é a calculadora agronômica; o laudo só declara o que precisa, e a calculadora o implementa,
 * o que mantém a dependência entre os módulos em um sentido só (calculadora -> laudo).
 */
public interface CationComplexCalculator {

    /**
     * Vazio quando os teores não permitem recalcular: Ca, Mg, K ou H+Al ausentes, ou algum teor
     * negativo (leitura com sinal errado).
     */
    Optional<CationComplex> calculate(LayerContents contents);
}
