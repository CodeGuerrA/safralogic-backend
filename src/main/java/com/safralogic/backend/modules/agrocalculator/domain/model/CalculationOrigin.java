package com.safralogic.backend.modules.agrocalculator.domain.model;

/**
 * Como o cálculo chegou ao histórico: com os teores de uma camada de laudo ou digitados,
 * pelo agrônomo ou pelo diagnóstico automático (INT-02). O automático é o único que o
 * sistema pode refazer sozinho: reprocessar o laudo troca os automáticos dele e nunca
 * toca nos que o agrônomo salvou.
 *
 * @param soilAnalysisLayerId camada do laudo dos teores; nula com teores digitados
 */
public record CalculationOrigin(Long soilAnalysisLayerId, boolean generatedAutomatically) {

    /** Salvo pelo agrônomo, com ou sem camada de laudo. */
    public static CalculationOrigin manual(Long soilAnalysisLayerId) {
        return new CalculationOrigin(soilAnalysisLayerId, false);
    }

    /** Gerado pelo diagnóstico a partir de uma camada do laudo. */
    public static CalculationOrigin automatic(Long soilAnalysisLayerId) {
        return new CalculationOrigin(soilAnalysisLayerId, true);
    }
}
