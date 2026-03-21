package com.safralogic.backend.modules.soilanalysis.api.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisResponse;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

@Mapper(componentModel = "spring")
public interface SoilAnalysisApiMapper {

    SoilAnalysisResponse toResponse(SoilAnalysis soilAnalysis);
}
