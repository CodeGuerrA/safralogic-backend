package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * O que o diagnóstico do laudo gerou no histórico do talhão e o que ficou pendente, em
 * texto para o agrônomo (INT-02). Pendência nunca vira cálculo com valor inventado.
 */
public record SoilDiagnosis(List<Generated> generated, List<String> pending) {

    /** Um cálculo gravado pelo diagnóstico, com a camada de onde saiu. */
    public record Generated(AgronomicMethod method, Long calculationId, String layer) {
    }
}
