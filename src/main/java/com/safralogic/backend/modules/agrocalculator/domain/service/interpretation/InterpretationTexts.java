package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;

/** Motivos e premissas que valem para mais de um manual. */
final class InterpretationTexts {

    static final String SURFACE_ONLY =
            "O manual da região só classifica a camada de 0 a 20 cm, e esta começa em 20 cm ou mais.";
    static final String NO_CLASS_IN_MANUAL = "O manual da região não classifica este atributo.";
    static final String MEHLICH_1 =
            "Considera o K extraído por Mehlich-1, o extrator padrão do manual: o laudo não informa o extrator.";
    static final String NO_PHOSPHORUS_EXTRACTOR =
            "A classe de P depende do extrator, e o laudo não o informa: sem classe.";
    static final String NO_CLAY_FOR_PHOSPHORUS =
            "A classe de P do manual depende do teor de argila, e o laudo não traz a argila.";
    static final String NO_CROP = "a cultura desta amostra não é conhecida: cadastre a cultura do talhão ou "
            + "ligue a amostra a ele.";
    static final String NO_TOTAL_CEC =
            "A classe de K depende da CTC a pH 7, e falta Ca, Mg, K ou H+Al para calculá-la.";

    /** K por outro extrator que o laudo diz: a tabela do manual é de Mehlich-1. */
    static String potassiumOtherExtractor(ReportedExtractor extractor) {
        return "O laudo informa o K por " + name(extractor) + ", e a tabela do manual é de Mehlich-1: sem classe.";
    }

    /** P por um extrator que a região não tabela. */
    static String phosphorusOtherExtractor(ReportedExtractor extractor, String tabled) {
        return "O laudo informa o P por " + name(extractor) + ", e o manual da região só classifica o P por "
                + tabled + ": sem classe.";
    }

    /** Número com vírgula, sem zeros à direita: "4,5". */
    static String decimal(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    static String name(ReportedExtractor extractor) {
        return switch (extractor) {
            case RESIN -> "resina";
            case MEHLICH_1 -> "Mehlich-1";
            case MEHLICH_3 -> "Mehlich-3";
            case BRAY_1 -> "Bray-1";
            case OTHER -> "um extrator fora da lista";
            case UNKNOWN -> "extrator não informado";
        };
    }

    private InterpretationTexts() {
    }
}
