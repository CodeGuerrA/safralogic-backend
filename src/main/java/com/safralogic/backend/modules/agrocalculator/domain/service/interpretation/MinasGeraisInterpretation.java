package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/**
 * Minas Gerais: Alvarez V. et al., cap. 5 da 5ª Aproximação (CFSEMG, 1999). Quadro 5.2 para Ca,
 * Mg, V% e m% (nota 11: no m%, "alto" e "muito alto" no lugar de "bom" e "muito bom"); Quadro
 * 5.3 para o K, uma classe só, porque em MG a capacidade tampão pouco muda a extração.
 */
public class MinasGeraisInterpretation implements RegionalInterpretation {

    private static final String MANUAL =
            "Recomendações para o uso de corretivos e fertilizantes em Minas Gerais, 5ª Aproximação (Ribeiro, Guimarães & Alvarez V., eds.; CFSEMG, 1999)";

    private static final String BOOK = "Alvarez V. et al. (1999), 5ª Aproximação (CFSEMG), ";
    private static final String TABLE_5_2 = BOOK + "Quadro 5.2";

    private static final InterpretationTable CALCIUM = InterpretationTable.of(TABLE_5_2, InterpretationUnit.CMOLC_DM3,
            upTo("Muito baixo", "0.40"), upTo("Baixo", "1.20"), upTo("Médio", "2.40"), upTo("Bom", "4.00"),
            above("Muito bom"));
    private static final InterpretationTable MAGNESIUM = InterpretationTable.of(TABLE_5_2,
            InterpretationUnit.CMOLC_DM3, upTo("Muito baixo", "0.15"), upTo("Baixo", "0.45"), upTo("Médio", "0.90"),
            upTo("Bom", "1.50"), above("Muito bom"));
    private static final InterpretationTable ALUMINUM_SATURATION = InterpretationTable.of(TABLE_5_2,
            InterpretationUnit.PERCENT, upTo("Muito baixo", "15.0"), upTo("Baixo", "30.0"), upTo("Médio", "50.0"),
            upTo("Alto", "75.0"), above("Muito alto"));
    private static final InterpretationTable BASE_SATURATION = InterpretationTable.of(TABLE_5_2,
            InterpretationUnit.PERCENT, upTo("Muito baixo", "20.0"), upTo("Baixo", "40.0"), upTo("Médio", "60.0"),
            upTo("Bom", "80.0"), above("Muito bom"));
    private static final InterpretationTable POTASSIUM = InterpretationTable.of(BOOK + "Quadro 5.3",
            InterpretationUnit.MG_DM3, upTo("Muito baixo", "15"), upTo("Baixo", "40"), upTo("Médio", "70"),
            upTo("Bom", "120"), above("Muito bom"));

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
        return TableChoice.surfaceOnly(context, POTASSIUM, InterpretationTexts.MEHLICH_1);
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, BASE_SATURATION);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, ALUMINUM_SATURATION);
    }
}
