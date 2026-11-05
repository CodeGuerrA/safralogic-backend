package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.util.UUID;

/**
 * Como o cálculo chegou ao histórico: com os teores de uma camada de laudo ou digitados,
 * pelo agrônomo ou pelo diagnóstico automático (INT-02). O automático é o único que o
 * sistema pode refazer sozinho: reprocessar o laudo troca os automáticos dele e nunca
 * toca nos que o agrônomo salvou.
 *
 * @param soilAnalysisLayerId camada do laudo dos teores; nula com teores digitados
 * @param clientRequestId     identificador de envio do app offline (opcional): o reenvio do mesmo
 *                            cálculo devolve o já gravado em vez de gravar outro
 */
public record CalculationOrigin(Long soilAnalysisLayerId, boolean generatedAutomatically, UUID clientRequestId) {

    public CalculationOrigin(Long soilAnalysisLayerId, boolean generatedAutomatically) {
        this(soilAnalysisLayerId, generatedAutomatically, null);
    }

    /** Salvo pelo agrônomo, com ou sem camada de laudo. */
    public static CalculationOrigin manual(Long soilAnalysisLayerId) {
        return new CalculationOrigin(soilAnalysisLayerId, false, null);
    }

    /** Salvo pelo agrônomo no app, com identificador de envio para o reenvio não duplicar. */
    public static CalculationOrigin manual(Long soilAnalysisLayerId, UUID clientRequestId) {
        return new CalculationOrigin(soilAnalysisLayerId, false, clientRequestId);
    }

    /** Gerado pelo diagnóstico a partir de uma camada do laudo. */
    public static CalculationOrigin automatic(Long soilAnalysisLayerId) {
        return new CalculationOrigin(soilAnalysisLayerId, true, null);
    }
}
