package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/**
 * São Paulo: Raij et al., Boletim Técnico 100 (IAC), 2ª ed., 1996 — a mesma edição da CALC-09;
 * a de 2022 não está aberta para conferir (decisão do Carlos, 30/09). Quadros 4.1 (K), 4.2
 * (V%, camada arável) e 4.3 (Ca e Mg), em mmolc/dm³. Para o K o Boletim diz que os extratores
 * dão resultados comparáveis, então aqui não há premissa de extrator. O m% não tem classe.
 */
public class SaoPauloInterpretation implements RegionalInterpretation {

    private static final String MANUAL =
            "Recomendações de adubação e calagem para o Estado de São Paulo, Boletim Técnico 100, 2ª ed. (Raij, Cantarella, Quaggio & Furlani, eds.; IAC, 1996)";

    private static final String BOOK = "Raij et al. (1996), Boletim 100 (IAC), 2ª ed., ";

    private static final InterpretationTable POTASSIUM = InterpretationTable.of(BOOK + "Quadro 4.1",
            InterpretationUnit.MMOLC_DM3, upTo("Muito baixo", "0.7"), upTo("Baixo", "1.5"), upTo("Médio", "3.0"),
            upTo("Alto", "6.0"), above("Muito alto"));
    private static final InterpretationTable BASE_SATURATION = InterpretationTable.of(BOOK + "Quadro 4.2",
            InterpretationUnit.PERCENT, upTo("Muito baixa", "25"), upTo("Baixa", "50"), upTo("Média", "70"),
            upTo("Alta", "90"), above("Muito alta"));
    private static final InterpretationTable CALCIUM = InterpretationTable.of(BOOK + "Quadro 4.3",
            InterpretationUnit.MMOLC_DM3, upTo("Baixo", "3"), upTo("Médio", "7"), above("Alto"));
    private static final InterpretationTable MAGNESIUM = InterpretationTable.of(BOOK + "Quadro 4.3",
            InterpretationUnit.MMOLC_DM3, upTo("Baixo", "4"), upTo("Médio", "8"), above("Alto"));

    @Override
    public String manual() {
        return MANUAL;
    }

    @Override
    public TableChoice calcium(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, CALCIUM);
    }

    @Override
    public TableChoice magnesium(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, MAGNESIUM);
    }

    @Override
    public TableChoice potassium(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, POTASSIUM);
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, BASE_SATURATION);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.unavailable(InterpretationTexts.NO_CLASS_IN_MANUAL);
    }
}
