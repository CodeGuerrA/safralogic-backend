package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.SoilDiagnosis;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "O que o diagnóstico do laudo gravou no histórico do talhão e o que ficou pendente")
public record SoilDiagnosisResponse(
        @Schema(description = "Cálculos gravados como automáticos") List<GeneratedResponse> generated,
        @Schema(description = "O que não foi calculado e por quê", example = "[\"Calagem: A Circular Técnica 33 (Embrapa Cerrados) afirma V 50% só para a soja: escolha o V2 de Milho pelo manual.\"]") List<String> pending) {

    public record GeneratedResponse(
            @Schema(example = "LIMING_BASE_SATURATION") String method,
            @Schema(description = "Id do cálculo no histórico") Long calculationId,
            @Schema(example = "camada de 0 a 20 cm") String layer) {
    }

    public static SoilDiagnosisResponse from(SoilDiagnosis diagnosis) {
        return new SoilDiagnosisResponse(
                diagnosis.generated().stream()
                        .map(item -> new GeneratedResponse(item.method().name(), item.calculationId(), item.layer()))
                        .toList(),
                diagnosis.pending());
    }
}
