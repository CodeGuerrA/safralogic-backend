package com.safralogic.backend.modules.cycle.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

/**
 * A safra como o assistente a enxerga, sem a entidade: a situação, o início e o que a colheita já tem (nulo antes
 * de lançada). Quem lê de fora do módulo recebe isto, e não o modelo de domínio.
 */
public record SeasonView(Long cycleId, Long fieldId, String name, String culture, CycleStatus status,
        LocalDate startDate, BigDecimal harvestedBags, BigDecimal harvestedAreaHectares, BigDecimal salePricePerBag) {

    public static SeasonView of(Cycle cycle) {
        return new SeasonView(cycle.getId(), cycle.getFieldId(), cycle.getName(), cycle.getCulture(),
                cycle.getStatus(), cycle.getStartDate(), cycle.getHarvestedBags(), cycle.getHarvestedAreaHectares(),
                cycle.getSalePricePerBag());
    }
}
