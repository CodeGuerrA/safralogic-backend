package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

/**
 * Um passo da fita de cálculo: a fórmula, a mesma fórmula com os números do
 * laudo substituídos e o resultado, com a fonte daquele passo. É o que deixa o
 * agrônomo refazer a conta à mão e assinar a recomendação.
 *
 * substitution já vem formatada em pt-BR (AgronomicFormat): operandos com até
 * 4 casas, para a conta à mão fechar; resultado na escala exibida, pela NBR 5891.
 * reference é o ponteiro curto da fonte do passo (a referência completa segue no
 * método); nula nos passos que são só aritmética, como o total da área.
 */
public record CalculationStep(
        String label,
        String formula,
        String substitution,
        BigDecimal result,
        String unit,
        String reference) {
}
