package com.safralogic.backend.modules.cycle.api.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

@Mapper(componentModel = "spring")
public interface CycleApiMapper {
    CycleResponse toResponse(Cycle cycle);
}
