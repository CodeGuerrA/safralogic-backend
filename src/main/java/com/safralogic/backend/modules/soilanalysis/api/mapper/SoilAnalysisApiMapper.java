package com.safralogic.backend.modules.soilanalysis.api.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.soilanalysis.api.dto.response.EditedFieldResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.IndexCheckResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.OutOfRangeValueResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisLayerResponse;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisResponse;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

@Mapper(componentModel = "spring")
public interface SoilAnalysisApiMapper {

    SoilAnalysisResponse toResponse(SoilAnalysis soilAnalysis);

    SoilAnalysisLayerResponse toLayerResponse(SoilAnalysisLayer layer);

    List<SoilAnalysisLayerResponse> toLayerResponses(List<SoilAnalysisLayer> layers);

    IndexCheckResponse toIndexCheckResponse(IndexCheck check);

    OutOfRangeValueResponse toOutOfRangeValueResponse(OutOfRangeValue value);

    /**
     * Ordem do enum, não a do jsonb (o Postgres reordena as chaves): a lista sai
     * sempre na ordem em que o laudo é lido. Camada nunca revisada vem sem coluna.
     */
    default List<EditedFieldResponse> toEditedFieldResponses(Map<EditableLayerField, BigDecimal> editedFields) {
        if (editedFields == null) {
            return List.of();
        }
        return editedFields.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new EditedFieldResponse(entry.getKey().name(), entry.getValue()))
                .toList();
    }
}
