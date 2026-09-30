package com.safralogic.backend.modules.agrocalculator.application.document;

import java.time.LocalDateTime;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * O cálculo gravado como documento (CALC-11): o snapshot com rótulos em pt-BR e os
 * números na escala gravada, pronto para o PDF da recomendação e o CSV do talhão.
 * Nada aqui é recalculado.
 *
 * @param assumptions  premissas do método no dia; nulas nos cálculos gravados antes da CALC-11
 * @param reportOrigin laudo e camada dos teores; nula com teores digitados ou antes da CALC-11
 * @param results      o que o produtor lê primeiro (dose, total, custo, classes)
 * @param notes        avisos e motivos gravados com o resultado
 */
public record SoilCalculationDocument(Long id, Long fieldId, AgronomicMethod method, String methodName,
        String formula, String source, List<String> assumptions, String reportOrigin, LocalDateTime createdAt,
        List<DocumentValue> inputs, List<DocumentValue> results, List<DocumentStep> steps, List<String> notes) {

    /** @param unit nula quando o valor não tem unidade (índice SMP, cultura) */
    public record DocumentValue(String label, String value, String unit) {
    }

    /** Um passo da fita como foi gravado; result e unit nulos nos passos de decisão. */
    public record DocumentStep(String label, String formula, String substitution, String result, String unit,
            String reference) {
    }
}
