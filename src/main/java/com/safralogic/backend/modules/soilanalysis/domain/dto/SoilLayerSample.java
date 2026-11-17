package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.math.BigDecimal;

/**
 * A camada de um laudo, só com o que a granulometria precisa: o talhão ligado à amostra, a faixa de profundidade e as
 * frações de argila, silte e areia. Sem a entidade.
 */
public record SoilLayerSample(Long fieldId, Integer depthFromCm, Integer depthToCm, BigDecimal clayPercent,
        BigDecimal siltPercent, BigDecimal sandPercent) {
}
