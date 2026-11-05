package com.safralogic.backend.modules.agrocalculator.domain.entity;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;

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
 * assinadas pelo agrônomo - o oposto de rastreabilidade. Pelo mesmo motivo, as
 * premissas do método e a origem dos teores (laudo e camada) são copiadas (CALC-11);
 * cálculos gravados antes disso ficam sem elas, e o documento diz isso.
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
    /** Premissas do método no dia do cálculo; nulas nos gravados antes da CALC-11. */
    private List<String> assumptions;
    /** Laudo e camada de onde vieram os teores; nula com teores digitados ou antes da CALC-11. */
    private SoilReportOrigin reportOrigin;
    /** Gerado pelo diagnóstico automático (INT-02): o único que reprocessar o laudo pode trocar. */
    private boolean generatedAutomatically;
    private String createdBy;
    private LocalDateTime createdAt;
    /** Identificador de envio do app offline (idempotência, por usuário); nulo no web. */
    private UUID clientRequestId;

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }

    public static SoilCalculation of(Long fieldId, Long cycleId, AgronomicMethod method,
            Map<String, Object> input, Map<String, Object> result, SoilReportOrigin reportOrigin,
            String createdBy) {
        return SoilCalculation.builder()
                .fieldId(fieldId)
                .cycleId(cycleId)
                .method(method)
                .methodName(method.getMethodName())
                .formula(method.getFormula())
                .source(method.getSource())
                .input(input)
                .result(result)
                .assumptions(method.getAssumptions())
                .reportOrigin(reportOrigin)
                .createdBy(createdBy)
                .build();
    }
}
