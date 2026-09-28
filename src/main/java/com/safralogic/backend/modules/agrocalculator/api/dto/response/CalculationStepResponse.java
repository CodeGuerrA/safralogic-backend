package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.CalculationStep;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Passo da fita de cálculo: fórmula, números substituídos, resultado e fonte")
public record CalculationStepResponse(
        @Schema(description = "O que o passo calcula", example = "Necessidade de calagem (NC)") String label,
        @Schema(description = "Fórmula simbólica", example = "NC = T × (V2 − V1) / 100 × f") String formula,
        @Schema(description = "Fórmula com os números do laudo, em pt-BR", example = "10 × (70 − 40) / 100 × 1,25 = 3,75") String substitution,
        @Schema(description = "Resultado do passo, na escala exibida", example = "3.75") BigDecimal result,
        @Schema(description = "Unidade do resultado; ausente quando adimensional", example = "t/ha") String unit,
        @Schema(description = "Fonte do passo; ausente quando é só aritmética", example = "Circular Técnica 33 (Embrapa Cerrados)") String reference) {

    public static List<CalculationStepResponse> from(List<CalculationStep> steps) {
        return steps.stream()
                .map(step -> new CalculationStepResponse(step.label(), step.formula(), step.substitution(),
                        step.result(), step.unit(), step.reference()))
                .toList();
    }
}
