package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.below;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/**
 * Cerrado: Sousa & Lobato (eds.), Cerrado: correção do solo e adubação, 2ª ed. (Embrapa, 2004;
 * 7ª impressão, 2017), Anexo 6 — Interpretação dos resultados da análise química do solo para
 * culturas anuais. As tabelas 3, 9 e 12 são da camada de 0 a 20 cm; a 4 é do Ca abaixo de 20
 * cm; a 5, do m% em qualquer camada.
 */
public class CerradoInterpretation implements RegionalInterpretation {

    private static final String MANUAL =
            "Cerrado: correção do solo e adubação, 2ª ed. (Sousa & Lobato, eds.; Embrapa Informação Tecnológica, 2004)";

    private static final String BOOK = "Sousa & Lobato (2004), Cerrado: correção do solo e adubação, Anexo 6, ";
    private static final BigDecimal POTASSIUM_CEC_LIMIT = new BigDecimal("4.0");

    private static final InterpretationTable CALCIUM = InterpretationTable.of(BOOK + "Tabela 3",
            InterpretationUnit.CMOLC_DM3, below("Baixo", "1.5"), upTo("Adequado", "7.0"), above("Alto"));
    private static final InterpretationTable CALCIUM_SUBSOIL = InterpretationTable.of(BOOK + "Tabela 4",
            InterpretationUnit.CMOLC_DM3, below("Muito baixo", "0.1"), upTo("Baixo", "0.5"), above("Adequado"));
    private static final InterpretationTable MAGNESIUM = InterpretationTable.of(BOOK + "Tabela 3",
            InterpretationUnit.CMOLC_DM3, below("Baixo", "0.5"), upTo("Adequado", "2.0"), above("Alto"));
    private static final InterpretationTable ALUMINUM_SATURATION = InterpretationTable.of(BOOK + "Tabela 5",
            InterpretationUnit.PERCENT, below("Baixa", "20"), upTo("Alta", "60"), above("Muito alta"));
    private static final InterpretationTable BASE_SATURATION = InterpretationTable.of(BOOK + "Tabela 9",
            InterpretationUnit.PERCENT, upTo("Baixo", "20"), upTo("Médio", "35"), upTo("Adequado", "60"),
            upTo("Alto", "70"), above("Muito alto"));
    private static final InterpretationTable POTASSIUM_LOW_CEC = InterpretationTable.of(
            BOOK + "Tabela 12 (CTC a pH 7 menor que 4 cmolc/dm³)", InterpretationUnit.MG_DM3,
            upTo("Baixo", "15"), upTo("Médio", "30"), upTo("Adequado", "40"), above("Alto"));
    private static final InterpretationTable POTASSIUM_HIGH_CEC = InterpretationTable.of(
            BOOK + "Tabela 12 (CTC a pH 7 igual ou maior que 4 cmolc/dm³)", InterpretationUnit.MG_DM3,
            upTo("Baixo", "25"), upTo("Médio", "50"), upTo("Adequado", "80"), above("Alto"));

    @Override
    public String manual() {
        return MANUAL;
    }

    private static final String RAINFED = "Considera sistema de sequeiro: o manual tem outra tabela para o "
            + "irrigado, e o talhão não diz se é irrigado.";
    private static final String MICRONUTRIENT_EXTRACTORS = "Considera B por água quente e Cu, Mn e Zn por "
            + "Mehlich-1, os extratores da Tabela 10: o laudo não informa o extrator.";
    private static final BigDecimal CLAY_SANDY = new BigDecimal("15");
    private static final BigDecimal CLAY_MEDIUM = new BigDecimal("35");
    private static final BigDecimal CLAY_CLAYEY = new BigDecimal("60");
    private static final String[] TEXTURE = { "argila até 15 %", "argila de 16 a 35 %", "argila de 36 a 60 %",
            "argila acima de 60 %" };

    /** Tabela 6 (sequeiro, Mehlich-1), uma por linha de argila. */
    private static final List<InterpretationTable> PHOSPHORUS_MEHLICH_RAINFED = List.of(
            phosphorusRow(0, "6.0", "12.0", "18.0", "25.0"),
            phosphorusRow(1, "5.0", "10.0", "15.0", "20.0"),
            phosphorusRow(2, "3.0", "5.0", "8.0", "12.0"),
            phosphorusRow(3, "2.0", "3.0", "4.0", "6.0"));
    private static final InterpretationTable PHOSPHORUS_RESIN_RAINFED = InterpretationTable.of(
            BOOK + "Tabela 8 (resina, sequeiro)", InterpretationUnit.MG_DM3, upTo("Muito baixo", "5"),
            upTo("Baixo", "8"), upTo("Médio", "14"), upTo("Adequado", "20"), above("Alto"));
    /** Tabela 1, em %: abaixo de, de ... a ..., de ... a ..., acima de. */
    private static final List<InterpretationTable> ORGANIC_MATTER = List.of(
            organicMatterRow(0, "0.8", "1.0", "1.5"),
            organicMatterRow(1, "1.6", "2.0", "3.0"),
            organicMatterRow(2, "2.4", "3.0", "4.5"),
            organicMatterRow(3, "2.8", "3.5", "5.2"));
    private static final InterpretationTable SULFUR = InterpretationTable.of(
            BOOK + "Tabela 11 (média de 0-20 e 20-40 cm)", InterpretationUnit.MG_DM3, upTo("Baixo", "4"),
            upTo("Médio", "9"), above("Alto"));
    private static final Map<InterpretedAttribute, InterpretationTable> MICRONUTRIENTS = Map.of(
            InterpretedAttribute.BORON, micronutrient("B, água quente", "0.2", "0.5"),
            InterpretedAttribute.COPPER, micronutrient("Cu, Mehlich-1", "0.4", "0.8"),
            InterpretedAttribute.MANGANESE, micronutrient("Mn, Mehlich-1", "1.9", "5.0"),
            InterpretedAttribute.ZINC, micronutrient("Zn, Mehlich-1", "1.0", "1.6"));

    private static InterpretationTable phosphorusRow(int row, String veryLow, String low, String medium,
            String adequate) {
        return InterpretationTable.of(BOOK + "Tabela 6 (Mehlich-1, sequeiro, " + TEXTURE[row] + ")",
                InterpretationUnit.MG_DM3, upTo("Muito baixo", veryLow), upTo("Baixo", low), upTo("Médio", medium),
                upTo("Adequado", adequate), above("Alto"));
    }

    private static InterpretationTable organicMatterRow(int row, String lowBelow, String medium, String adequate) {
        return InterpretationTable.of(BOOK + "Tabela 1 (" + TEXTURE[row] + ")", InterpretationUnit.PERCENT,
                below("Baixa", lowBelow), upTo("Média", medium), upTo("Adequada", adequate), above("Alta"));
    }

    /** Tabela 10: "< baixo", "médio até", "> alto". */
    private static InterpretationTable micronutrient(String label, String lowBelow, String medium) {
        return InterpretationTable.of(BOOK + "Tabela 10 (" + label + ")", InterpretationUnit.MG_DM3,
                below("Baixo", lowBelow), upTo("Médio", medium), above("Alto"));
    }

    @Override
    public TableChoice calcium(InterpretationContext context) {
        return TableChoice.use(context.subsoil() ? CALCIUM_SUBSOIL : CALCIUM);
    }

    @Override
    public TableChoice magnesium(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, MAGNESIUM);
    }

    @Override
    public TableChoice potassium(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        if (context.totalCec() == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_TOTAL_CEC);
        }
        return TableChoice.mehlich1Potassium(context, context.totalCec().compareTo(POTASSIUM_CEC_LIMIT) < 0
                ? POTASSIUM_LOW_CEC
                : POTASSIUM_HIGH_CEC);
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, BASE_SATURATION);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.use(ALUMINUM_SATURATION);
    }

    /** Tabela 6 (Mehlich-1, pela argila) ou 8 (resina), as de sequeiro (decisão do Carlos, 30/09). */
    @Override
    public TableChoice phosphorus(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        ReportedExtractor extractor = TableChoice.phosphorusExtractor(context);
        if (extractor == ReportedExtractor.RESIN) {
            return TableChoice.use(PHOSPHORUS_RESIN_RAINFED, RAINFED);
        }
        if (extractor != ReportedExtractor.MEHLICH_1) {
            return TableChoice.unavailable(extractor == ReportedExtractor.UNKNOWN
                    ? InterpretationTexts.NO_PHOSPHORUS_EXTRACTOR
                    : InterpretationTexts.phosphorusOtherExtractor(extractor, "Mehlich-1 ou resina"));
        }
        BigDecimal clay = context.extended().clayPercent();
        if (clay == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_CLAY_FOR_PHOSPHORUS);
        }
        return TableChoice.use(PHOSPHORUS_MEHLICH_RAINFED.get(textureRow(clay)), RAINFED);
    }

    /** Tabela 1, em %, pela textura (Tabela 3 do livro: argila até 15, 16-35, 36-60 e acima de 60 %). */
    @Override
    public TableChoice organicMatter(InterpretationContext context) {
        BigDecimal clay = context.extended().clayPercent();
        if (clay == null) {
            return TableChoice.unavailable("A classe de MO do Cerrado depende da textura, e o laudo não traz a argila.");
        }
        return TableChoice.surfaceOnly(context, ORGANIC_MATTER.get(textureRow(clay)));
    }

    /** Tabela 11: a média do S das camadas de 0-20 e 20-40 cm, lida na linha da de 0-20 (decisão do Carlos). */
    @Override
    public TableChoice sulfur(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable("O manual classifica o S pela média das camadas de 0 a 20 e de 20 a 40 cm: "
                    + "a classe aparece na camada de 0 a 20 cm.");
        }
        BigDecimal subsoil = context.extended().subsoilSulfur();
        if (subsoil == null) {
            return TableChoice.unavailable("O manual classifica o S pela média das camadas de 0 a 20 e de 20 a 40 cm, "
                    + "e o laudo não traz o S da camada de 20 a 40 cm deste ponto.");
        }
        BigDecimal surface = context.extended().sulfur();
        BigDecimal mean = surface.add(subsoil).divide(BigDecimal.TWO);
        return TableChoice.useValue(SULFUR, mean, "Média do S de 0 a 20 cm (" + InterpretationTexts.decimal(surface)
                + ") e de 20 a 40 cm (" + InterpretationTexts.decimal(subsoil) + "), como a Tabela 11 manda.");
    }

    /** Tabela 10 (0-20 cm): B por água quente; Cu, Mn e Zn por Mehlich-1. O Fe não tem classe no Anexo 6. */
    @Override
    public TableChoice micronutrient(InterpretedAttribute attribute, InterpretationContext context) {
        InterpretationTable table = MICRONUTRIENTS.get(attribute);
        if (table == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_CLASS_IN_MANUAL);
        }
        return TableChoice.surfaceOnly(context, table, MICRONUTRIENT_EXTRACTORS);
    }

    /** Linha da tabela pela argila: até 15, 16 a 35, 36 a 60 e acima de 60 %. */
    private static int textureRow(BigDecimal clay) {
        if (clay.compareTo(CLAY_SANDY) <= 0) {
            return 0;
        }
        if (clay.compareTo(CLAY_MEDIUM) <= 0) {
            return 1;
        }
        return clay.compareTo(CLAY_CLAYEY) <= 0 ? 2 : 3;
    }
}
