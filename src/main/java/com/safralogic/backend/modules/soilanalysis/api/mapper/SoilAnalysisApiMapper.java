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
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.api.dto.response.LayerReadingResponse;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SoilAnalysisApiMapper {

    SoilAnalysisResponse toResponse(SoilAnalysis soilAnalysis);

    @Mapping(target = "analysisId", source = "soilAnalysisId")
    @Mapping(target = "editedFields",
            expression = "java(toEditedFieldResponses(layer.getEditedFields(), layer.getOriginalReadings()))")
    SoilAnalysisLayerResponse toLayerResponse(SoilAnalysisLayer layer);

    List<SoilAnalysisLayerResponse> toLayerResponses(List<SoilAnalysisLayer> layers);

    IndexCheckResponse toIndexCheckResponse(IndexCheck check);

    OutOfRangeValueResponse toOutOfRangeValueResponse(OutOfRangeValue value);

    /**
     * Ordem do enum, não a do jsonb (o Postgres reordena as chaves): a lista sai
     * sempre na ordem em que o laudo é lido. Camada nunca revisada vem sem coluna.
     */
    default List<EditedFieldResponse> toEditedFieldResponses(Map<EditableLayerField, BigDecimal> editedFields,
            Map<EditableLayerField, LayerReading> originalReadings) {
        if (editedFields == null) {
            return List.of();
        }
        Map<EditableLayerField, LayerReading> readings = originalReadings == null ? Map.of() : originalReadings;
        return editedFields.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> {
                    LayerReading reading = readings.get(entry.getKey());
                    return new EditedFieldResponse(entry.getKey().name(), entry.getValue(),
                            reading == null ? null : reading.value(),
                            reading == null ? null : reading.unit().name());
                })
                .toList();
    }

    /** Mesma ordem do enum que os campos corrigidos. */
    default List<LayerReadingResponse> toReadingResponses(Map<EditableLayerField, LayerReading> readings) {
        if (readings == null) {
            return List.of();
        }
        return readings.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new LayerReadingResponse(entry.getKey().name(), entry.getValue().value(),
                        entry.getValue().unit().name()))
                .toList();
    }
}
