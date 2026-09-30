package com.safralogic.backend.modules.agrocalculator.application.service;

import java.util.EnumMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.PrintedContent;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilInterpretationService;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.service.FindSoilAnalysisLayerService.LayerWithReport;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;

import lombok.RequiredArgsConstructor;

/**
 * Classes de interpretação de uma camada do laudo (INT-01). A região é a da fazenda do laudo —
 * as amostras de um laudo são todas da mesma fazenda (EXT-09) —; a cultura, a do talhão da
 * amostra, que fica desconhecida enquanto a amostra de um laudo de várias não for ligada.
 */
@Service
@RequiredArgsConstructor
public class InterpretSoilLayerService {

    /** Os teores que a camada guarda como impressos e que as tabelas comparam. */
    private static final Map<EditableLayerField, InterpretedAttribute> PRINTED_ATTRIBUTES = Map.of(
            EditableLayerField.CALCIUM, InterpretedAttribute.CALCIUM,
            EditableLayerField.MAGNESIUM, InterpretedAttribute.MAGNESIUM,
            EditableLayerField.POTASSIUM, InterpretedAttribute.POTASSIUM);

    private final SoilAnalysisModuleFacade soilAnalysisFacade;
    private final FieldModuleFacade fieldFacade;
    private final FarmModuleFacade farmFacade;
    private final SoilInterpretationService interpretationService;

    @Transactional(readOnly = true)
    public SoilInterpretation interpret(Long soilAnalysisId, Long layerId, String userId) {
        LayerWithReport found = soilAnalysisFacade.findLayer(layerId, userId);
        SoilAnalysisLayer layer = found.layer();
        if (!soilAnalysisId.equals(layer.getSoilAnalysisId())) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_LAYER_NOT_FOUND,
                    "Camada " + layerId + " não é do laudo " + soilAnalysisId);
        }
        SoilAnalysis report = found.report();
        Long sampleFieldId = SampleField.of(report, layer,
                SampleField.isMultiSample(soilAnalysisFacade.listLayers(soilAnalysisId, userId)));

        Field reportField = fieldFacade.findFieldById(report.getFieldId(), userId);
        Farm farm = farmFacade.findFarmById(reportField.getFarmId(), userId);
        String crop = sampleFieldId == null ? null
                : sampleFieldId.equals(reportField.getId()) ? reportField.getCurrentCrop()
                        : fieldFacade.findFieldById(sampleFieldId, userId).getCurrentCrop();

        return interpretationService.interpret(new SoilInterpretationRequest(SoilRegion.ofUf(farm.getState()),
                layer.getDepthFromCm(), crop, layer.getCalcium(), layer.getMagnesium(), layer.getPotassium(),
                layer.getSodium(), layer.getAluminum(), layer.getPotentialAcidity(), printed(layer)));
    }

    private static Map<InterpretedAttribute, PrintedContent> printed(SoilAnalysisLayer layer) {
        Map<InterpretedAttribute, PrintedContent> printed = new EnumMap<>(InterpretedAttribute.class);
        PRINTED_ATTRIBUTES.forEach((field, attribute) -> {
            LayerReading reading = layer.getReadings() == null ? null : layer.getReadings().get(field);
            InterpretationUnit unit = reading == null || reading.unit() == null ? null : switch (reading.unit()) {
                case CMOLC_DM3 -> InterpretationUnit.CMOLC_DM3;
                case MMOLC_DM3 -> InterpretationUnit.MMOLC_DM3;
                case MG_DM3 -> InterpretationUnit.MG_DM3;
                case PERCENT, G_KG -> null;
            };
            if (unit != null && reading.value() != null) {
                printed.put(attribute, new PrintedContent(reading.value(), unit));
            }
        });
        return printed;
    }
}
