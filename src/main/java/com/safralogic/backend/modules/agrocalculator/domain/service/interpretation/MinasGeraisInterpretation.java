package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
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

    private static final String SHORT_CYCLE = "O Quadro 5.3 vale para a fertilidade média e culturas de ciclo "
            + "curto; na implantação e em perenes o manual pede outros níveis (cap. 5).";
    private static final String MICRONUTRIENT_EXTRACTORS = "Considera Zn, Mn, Fe e Cu por Mehlich-1 e B por água "
            + "quente, os extratores do Quadro 5.5: o laudo não informa o extrator.";
    private static final BigDecimal CLAY_60 = new BigDecimal("60");
    private static final BigDecimal CLAY_35 = new BigDecimal("35");
    private static final BigDecimal CLAY_15 = new BigDecimal("15");
    private static final List<InterpretationTable> PHOSPHORUS = List.of(
            phosphorusRow("argila de 60 a 100 %", "2.7", "5.4", "8.0", "12.0"),
            phosphorusRow("argila de 35 a 60 %", "4.0", "8.0", "12.0", "18.0"),
            phosphorusRow("argila de 15 a 35 %", "6.6", "12.0", "20.0", "30.0"),
            phosphorusRow("argila de 0 a 15 %", "10.0", "20.0", "30.0", "45.0"));
    private static final InterpretationTable ORGANIC_MATTER = InterpretationTable.of(TABLE_5_2,
            InterpretationUnit.DAG_KG, upTo("Muito baixo", "0.70"), upTo("Baixo", "2.00"), upTo("Médio", "4.00"),
            upTo("Bom", "7.00"), above("Muito bom"));
    private static final Map<InterpretedAttribute, InterpretationTable> MICRONUTRIENTS = Map.of(
            InterpretedAttribute.ZINC, micronutrient("Zn", "0.4", "0.9", "1.5", "2.2"),
            InterpretedAttribute.MANGANESE, micronutrient("Mn", "2", "5", "8", "12"),
            InterpretedAttribute.IRON, micronutrient("Fe", "8", "18", "30", "45"),
            InterpretedAttribute.COPPER, micronutrient("Cu", "0.3", "0.7", "1.2", "1.8"),
            InterpretedAttribute.BORON, micronutrient("B", "0.15", "0.35", "0.60", "0.90"));

    private static InterpretationTable phosphorusRow(String clay, String veryLow, String low, String medium,
            String good) {
        return InterpretationTable.of(BOOK + "Quadro 5.3 (Mehlich-1, " + clay + ")", InterpretationUnit.MG_DM3,
                upTo("Muito baixo", veryLow), upTo("Baixo", low), upTo("Médio", medium), upTo("Bom", good),
                above("Muito bom"));
    }

    private static InterpretationTable micronutrient(String element, String veryLow, String low, String medium,
            String good) {
        return InterpretationTable.of(BOOK + "Quadro 5.5 (" + element + ")", InterpretationUnit.MG_DM3,
                upTo("Muito baixo", veryLow), upTo("Baixo", low), upTo("Médio", medium), upTo("Bom", good),
                above("Alto"));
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
        return context.subsoil()
                ? TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY)
                : TableChoice.mehlich1Potassium(context, POTASSIUM);
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, BASE_SATURATION);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, ALUMINUM_SATURATION);
    }

    /** Quadro 5.3 pela argila, Mehlich-1; a linha pelo P-rem fica de fora (o laudo não traz o P-rem). */
    @Override
    public TableChoice phosphorus(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        ReportedExtractor extractor = TableChoice.phosphorusExtractor(context);
        if (extractor != ReportedExtractor.MEHLICH_1) {
            return TableChoice.unavailable(extractor == ReportedExtractor.UNKNOWN
                    ? InterpretationTexts.NO_PHOSPHORUS_EXTRACTOR
                    : InterpretationTexts.phosphorusOtherExtractor(extractor, "Mehlich-1"));
        }
        BigDecimal clay = context.extended().clayPercent();
        if (clay == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_CLAY_FOR_PHOSPHORUS);
        }
        return TableChoice.use(PHOSPHORUS.get(clayRow(clay)), SHORT_CYCLE);
    }

    @Override
    public TableChoice organicMatter(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, ORGANIC_MATTER);
    }

    @Override
    public TableChoice sulfur(InterpretationContext context) {
        return TableChoice.unavailable("O Quadro 5.4 classifica o S pelo fósforo remanescente (P-rem), que o laudo "
                + "não traz para a calculadora.");
    }

    /** Quadro 5.5: Zn, Mn, Fe e Cu por Mehlich-1, B por água quente. */
    @Override
    public TableChoice micronutrient(InterpretedAttribute attribute, InterpretationContext context) {
        return TableChoice.surfaceOnly(context, MICRONUTRIENTS.get(attribute), MICRONUTRIENT_EXTRACTORS);
    }

    /** Linhas "60 - 100", "35 - 60", "15 - 35" e "0 - 15": o limite comum fica na linha de cima. */
    private static int clayRow(BigDecimal clay) {
        if (clay.compareTo(CLAY_60) >= 0) {
            return 0;
        }
        if (clay.compareTo(CLAY_35) >= 0) {
            return 1;
        }
        return clay.compareTo(CLAY_15) >= 0 ? 2 : 3;
    }
}
