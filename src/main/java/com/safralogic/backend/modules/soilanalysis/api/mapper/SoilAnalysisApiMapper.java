package com.safralogic.backend.modules.soilanalysis.api.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.soilanalysis.api.dto.response.IndexCheckResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.OutOfRangeValueResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisLayerResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisResponse;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

@Mapper(componentModel = "spring")
public interface SoilAnalysisApiMapper {

    SoilAnalysisResponse toResponse(SoilAnalysis soilAnalysis);

    SoilAnalysisLayerResponse toLayerResponse(SoilAnalysisLayer layer);

    List<SoilAnalysisLayerResponse> toLayerResponses(List<SoilAnalysisLayer> layers);

    IndexCheckResponse toIndexCheckResponse(IndexCheck check);

    OutOfRangeValueResponse toOutOfRangeValueResponse(OutOfRangeValue value);
}
