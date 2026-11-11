package com.safralogic.backend.modules.agrocalculator.application.service;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;

/**
 * Tradução explícita dos enums do laudo para os da calculadora. Antes era {@code valueOf(x.name())}:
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
}
