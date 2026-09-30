package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

/** Motivos e premissas que valem para mais de um manual. */
final class InterpretationTexts {

    static final String SURFACE_ONLY =
            "O manual da região só traz esta classe para a camada de 0 a 20 cm, e esta camada começa em 20 cm ou mais.";
    static final String NO_CLASS_IN_MANUAL = "O manual da região não classifica este atributo.";
    static final String MEHLICH_1 =
            "Considera o K extraído por Mehlich-1, o extrator padrão do manual: o laudo não informa o extrator.";
    static final String NO_TOTAL_CEC =
            "A classe de K depende da CTC a pH 7, e falta Ca, Mg, K ou H+Al para calculá-la.";

    private InterpretationTexts() {
    }
}
