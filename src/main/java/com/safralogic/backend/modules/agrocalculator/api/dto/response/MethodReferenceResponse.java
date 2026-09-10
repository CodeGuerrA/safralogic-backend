package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Manual que sustenta o cálculo. Viaja junto do resultado para que a
 * recomendação seja auditável sem sair da resposta.
 */
@Schema(description = "Método agronômico, fórmula, fonte bibliográfica e premissas do cálculo")
public record MethodReferenceResponse(
        @Schema(example = "LIMING_BASE_SATURATION") String code,
        @Schema(example = "Necessidade de calagem pelo método da saturação por bases") String name,
        @Schema(example = "NC (t/ha) = T x (V2 - V1) / 100 x f, onde f = 100 / PRNT") String formula,
        @Schema(example = "SOUSA, D. M. G. de; LOBATO, E. Correção do solo e adubação da cultura da soja. Planaltina: EMBRAPA-CPAC, 1996. (Circular Técnica, 33).") String source,
        List<String> assumptions) {

    public static MethodReferenceResponse from(AgronomicMethod method) {
        return new MethodReferenceResponse(
                method.name(),
                method.getMethodName(),
                method.getFormula(),
                method.getSource(),
                method.getAssumptions());
    }
}
