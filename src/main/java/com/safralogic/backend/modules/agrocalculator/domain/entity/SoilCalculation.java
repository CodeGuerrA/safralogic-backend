package com.safralogic.backend.modules.agrocalculator.domain.entity;

import java.time.LocalDateTime;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Cálculo agronômico gravado no histórico do talhão.
 *
 * É um snapshot imutável: além do código do método, guarda o nome, a fórmula e
 * a fonte bibliográfica vigentes no momento do cálculo. Sem essa cópia, uma
 * futura correção do enum reescreveria a metodologia de recomendações já
 * assinadas pelo agrônomo - o oposto de rastreabilidade.
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class SoilCalculation {

    private Long id;
    private Long fieldId;
    private Long cycleId;
    private AgronomicMethod method;
    private String methodName;
    private String formula;
    private String source;
    private Map<String, Object> input;
    private Map<String, Object> result;
    private String createdBy;
    private LocalDateTime createdAt;

    public static SoilCalculation of(Long fieldId, Long cycleId, AgronomicMethod method,
            Map<String, Object> input, Map<String, Object> result, String createdBy) {
        return SoilCalculation.builder()
                .fieldId(fieldId)
                .cycleId(cycleId)
                .method(method)
                .methodName(method.getMethodName())
                .formula(method.getFormula())
                .source(method.getSource())
                .input(input)
                .result(result)
                .createdBy(createdBy)
                .build();
    }
}
