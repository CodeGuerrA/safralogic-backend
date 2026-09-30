package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Registro do histórico. Fórmula e fonte vêm do snapshot gravado, não do enum
 * atual: é o que garante que o histórico continue contando a metodologia usada
 * no dia do cálculo.
 */
@Schema(description = "Cálculo agronômico gravado no histórico do talhão")
public record SoilCalculationResponse(
        Long id,
        Long fieldId,
        Long cycleId,
        @Schema(example = "LIMING_BASE_SATURATION") String method,
        String methodName,
        String formula,
        String source,
        @Schema(description = "Entrada informada no momento do cálculo") Map<String, Object> input,
        @Schema(description = "Resultado calculado pelo servidor") Map<String, Object> result,
        @Schema(description = "Premissas do método no dia do cálculo; ausentes nos gravados antes da CALC-11") List<String> assumptions,
        @Schema(description = "Laudo e camada de onde vieram os teores; ausente com teores digitados", example = "laudo.pdf, Laboratório X, camada de 0 a 20 cm") String reportOrigin,
        @Schema(description = "Gerado pelo diagnóstico automático do laudo (INT-02); falso quando salvo pelo agrônomo") boolean generatedAutomatically,
        String createdBy,
        LocalDateTime createdAt) {

    public static SoilCalculationResponse from(SoilCalculation calculation) {
        return new SoilCalculationResponse(
                calculation.getId(),
                calculation.getFieldId(),
                calculation.getCycleId(),
                calculation.getMethod().name(),
                calculation.getMethodName(),
                calculation.getFormula(),
                calculation.getSource(),
                calculation.getInput(),
                calculation.getResult(),
                calculation.getAssumptions(),
                calculation.getReportOrigin() == null ? null : calculation.getReportOrigin().description(),
                calculation.isGeneratedAutomatically(),
                calculation.getCreatedBy(),
                calculation.getCreatedAt());
    }
}
