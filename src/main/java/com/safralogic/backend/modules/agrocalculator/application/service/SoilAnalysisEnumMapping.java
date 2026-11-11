package com.safralogic.backend.modules.agrocalculator.application.service;

import java.util.Optional;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;

/**
 * Tradução do laudo para os tipos da calculadora: enums e amostra de solo. Antes era {@code valueOf(x.name())}:
 * se um lado ganhasse ou renomeasse uma constante, o erro só apareceria em execução. Com o
 * {@code switch} sem {@code default}, o compilador acusa a constante que ficou sem tradução.
 */
final class SoilAnalysisEnumMapping {

    private SoilAnalysisEnumMapping() {
    }

    /** Unidade da matéria orgânica; nula quando o laudo não traz unidade. */
    static InterpretationUnit organicMatterUnit(OrganicMatterUnit unit) {
        if (unit == null) {
            return null;
        }
        return switch (unit) {
            case G_DM3 -> InterpretationUnit.G_DM3;
            case PERCENT -> InterpretationUnit.PERCENT;
            case G_KG -> InterpretationUnit.G_KG;
            case DAG_KG -> InterpretationUnit.DAG_KG;
        };
    }

    /** Extrator de P ou K que o laudo imprimiu; nulo quando o laudo não o informa. */
    static ReportedExtractor extractor(NutrientExtractor extractor) {
        if (extractor == null) {
            return null;
        }
        return switch (extractor) {
            case RESIN -> ReportedExtractor.RESIN;
            case MEHLICH_1 -> ReportedExtractor.MEHLICH_1;
            case MEHLICH_3 -> ReportedExtractor.MEHLICH_3;
            case BRAY_1 -> ReportedExtractor.BRAY_1;
            case OTHER -> ReportedExtractor.OTHER;
            case UNKNOWN -> ReportedExtractor.UNKNOWN;
        };
    }

    /**
     * A amostra da camada em cmolc/dm3 (o laudo já vem assim), com o mínimo da soma de bases e da
     * CTC: Ca, Mg, K e H+Al lidos. Vazia quando falta algum. Regra única do diagnóstico e da
     * recomendação.
     */
    static Optional<SoilSample> cmolcSample(SoilAnalysisLayer layer) {
        if (layer.getCalcium() == null || layer.getMagnesium() == null || layer.getPotassium() == null
                || layer.getPotentialAcidity() == null) {
            return Optional.empty();
        }
        return Optional.of(new SoilSample(layer.getCalcium(), layer.getMagnesium(), layer.getPotassium(),
                layer.getSodium(), layer.getAluminum(), layer.getPotentialAcidity(), CationUnit.CMOLC_DM3));
    }
}
