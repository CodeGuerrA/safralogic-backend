package com.safralogic.backend.modules.cycle.api.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResultResponse;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

@Mapper(componentModel = "spring")
public interface CycleApiMapper {
    CycleResponse toResponse(Cycle cycle);

    /** Escrito à mão: junta dois objetos num só, e o nome de cada campo fica visível aqui. */
    default CycleResultResponse toResultResponse(CycleSeasonResult seasonResult) {
        Cycle cycle = seasonResult.cycle();
        SeasonResult result = seasonResult.result();
        return new CycleResultResponse(cycle.getId(), cycle.getName(), cycle.getCulture(), cycle.getStartDate(),
                cycle.getEndDate(), cycle.getStatus(), result.totalCost(), result.operationsWithoutCost(),
                result.areaHectares(), result.harvestedBags(), result.salePricePerBag(), result.costPerHectare(),
                result.productivityBagsPerHectare(), result.costPerBag(), result.grossRevenue(),
                result.operationalProfit(), result.profitabilityPercent(), result.breakEvenBagsPerHectare(), result.expectedSalePricePerBag(),
                result.breakEvenPriceSource());
    }
}
