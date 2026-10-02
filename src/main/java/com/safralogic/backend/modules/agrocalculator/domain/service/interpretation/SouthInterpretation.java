package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.below;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/**
 * RS e SC: Manual de Calagem e Adubação para os Estados do RS e de SC (CQFS-RS/SC, 2016),
 * cap. 6. Ca e Mg pela Tabela 6.11. O K depende do grupo de exigência da cultura (Tabela 6.7 e
 * Anexo 2) e da classe de CTC a pH 7 (Tabela 6.1): Tabelas 6.8, 6.9 e 6.10. O manual não
 * classifica V% nem m% — são critérios da calagem no cap. 5, não classes.
 */
public class SouthInterpretation implements RegionalInterpretation {

    private static final String MANUAL =
            "Manual de calagem e adubação para os Estados do Rio Grande do Sul e de Santa Catarina, 11ª ed. (SBCS, Núcleo Regional Sul, 2016)";

    private static final String BOOK = "Manual de Calagem e Adubação RS/SC (CQFS-RS/SC, 2016), ";
    private static final String[] POTASSIUM_TABLE = { "Tabela 6.8", "Tabela 6.9", "Tabela 6.10" };
    private static final String[] POTASSIUM_CLASSES = { "Muito baixo", "Baixo", "Médio", "Alto", "Muito alto" };
    /** Tetos das classes de CTC a pH 7 da Tabela 6.1: até 7,5; 7,6 a 15,0; 15,1 a 30,0; acima de 30,0. */
    private static final List<BigDecimal> CEC_CEILINGS =
            List.of(new BigDecimal("7.5"), new BigDecimal("15.0"), new BigDecimal("30.0"));
    private static final String[] CEC_COLUMNS =
            { "CTC a pH 7 até 7,5", "CTC a pH 7 de 7,6 a 15,0", "CTC a pH 7 de 15,1 a 30,0", "CTC a pH 7 acima de 30,0" };
    /**
     * Tetos em mg de K/dm³ de muito baixo, baixo, médio e alto, por grupo (1 a 3) e coluna de
     * CTC, na ordem das Tabelas 6.8 a 6.10.
     */
    private static final int[][][] POTASSIUM_CEILINGS = {
            { { 30, 60, 90, 180 }, { 45, 90, 135, 270 }, { 60, 120, 180, 360 }, { 70, 140, 210, 420 } },
            { { 20, 40, 60, 120 }, { 30, 60, 90, 180 }, { 40, 80, 120, 240 }, { 45, 90, 135, 270 } },
            { { 15, 30, 45, 90 }, { 20, 40, 60, 120 }, { 30, 60, 90, 180 }, { 35, 70, 105, 210 } } };
    /** Grupo de exigência em K do Anexo 2; algodão e café não estão na lista e ficam de fora. */
    private static final Map<FieldCrop, Integer> POTASSIUM_GROUP = potassiumGroups();

    private static final String[] PHOSPHORUS_TABLE = { "Tabela 6.3", "Tabela 6.4", "Tabela 6.5" };
    /** Tetos em mg de P/dm³ de muito baixo, baixo, médio e alto, por grupo (1 a 3) e classe de argila (1 a 4). */
    private static final String[][][] PHOSPHORUS_CEILINGS = {
            { { "5.0", "10.0", "15.0", "30.0" }, { "7.0", "14.0", "21.0", "42.0" }, { "10.0", "20.0", "30.0", "60.0" },
                    { "17.0", "34.0", "51.0", "102.0" } },
            { { "3.0", "6.0", "9.0", "18.0" }, { "4.0", "8.0", "12.0", "24.0" }, { "6.0", "12.0", "18.0", "36.0" },
                    { "10.0", "20.0", "30.0", "60.0" } },
            { { "1.5", "3.0", "4.5", "9.0" }, { "2.0", "4.0", "6.0", "12.0" }, { "3.0", "6.0", "9.0", "18.0" },
                    { "5.0", "10.0", "15.0", "30.0" } } };
    private static final InterpretationTable IRRIGATED_RICE_PHOSPHORUS = InterpretationTable.of(
            BOOK + "Tabela 6.6 (arroz irrigado, Grupo 4)", InterpretationUnit.MG_DM3, upTo("Muito baixo", "2.0"),
            upTo("Baixo", "4.0"), upTo("Médio", "6.0"), upTo("Alto", "12.0"), above("Muito alto"));
    /** Grupo de exigência em P do Anexo 2; algodão e café não estão na lista. */
    private static final Map<FieldCrop, Integer> PHOSPHORUS_GROUP = phosphorusGroups();
    private static final InterpretationTable ORGANIC_MATTER = InterpretationTable.of(BOOK + "Tabela 6.1",
            InterpretationUnit.PERCENT, upTo("Baixo", "2.5"), upTo("Médio", "5.0"), above("Alto"));
    private static final InterpretationTable SULFUR = InterpretationTable.of(BOOK + "Tabela 6.11",
            InterpretationUnit.MG_DM3, below("Baixo", "2.0"), upTo("Médio", "5.0"), above("Alto"));
    private static final InterpretationTable SULFUR_DEMANDING = InterpretationTable.of(
            BOOK + "Tabela 6.11 (nota 1: culturas exigentes em S)", InterpretationUnit.MG_DM3, below("Baixo", "2.0"),
            upTo("Médio", "10.0"), above("Alto"));
    /** Arroz irrigado, leguminosas (soja, feijão, amendoim, alfafa) e brássicas (canola). */
    private static final Set<FieldCrop> HIGH_SULFUR_CROPS = EnumSet.of(FieldCrop.IRRIGATED_RICE, FieldCrop.SOYBEAN,
            FieldCrop.BEAN, FieldCrop.PEANUT, FieldCrop.ALFALFA, FieldCrop.CANOLA);
    private static final String MICRONUTRIENT_EXTRACTORS = "Considera B por água quente e Cu, Zn e Mn pelos "
            + "extratores do manual (cap. 4): o laudo não informa o extrator.";
    private static final Map<InterpretedAttribute, InterpretationTable> MICRONUTRIENTS = Map.of(
            InterpretedAttribute.COPPER, InterpretationTable.of(BOOK + "Tabela 6.12 (Cu)", InterpretationUnit.MG_DM3,
                    below("Baixo", "0.2"), upTo("Médio", "0.4"), above("Alto")),
            InterpretedAttribute.ZINC, InterpretationTable.of(BOOK + "Tabela 6.12 (Zn)", InterpretationUnit.MG_DM3,
                    below("Baixo", "0.2"), upTo("Médio", "0.5"), above("Alto")),
            InterpretedAttribute.BORON, InterpretationTable.of(BOOK + "Tabela 6.12 (B)", InterpretationUnit.MG_DM3,
                    upTo("Baixo", "0.1"), upTo("Médio", "0.3"), above("Alto")),
            InterpretedAttribute.MANGANESE, InterpretationTable.of(BOOK + "Tabela 6.12 (Mn)", InterpretationUnit.MG_DM3,
                    below("Baixo", "2.5"), upTo("Médio", "5.0"), above("Alto")));

    private static final InterpretationTable CALCIUM = InterpretationTable.of(BOOK + "Tabela 6.11",
            InterpretationUnit.CMOLC_DM3, below("Baixo", "2.0"), upTo("Médio", "4.0"), above("Alto"));
    private static final InterpretationTable MAGNESIUM = InterpretationTable.of(BOOK + "Tabela 6.11",
            InterpretationUnit.CMOLC_DM3, below("Baixo", "0.5"), upTo("Médio", "1.0"), above("Alto"));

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
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        if (context.crop() == null || context.crop().isBlank()) {
            return TableChoice.unavailable("A classe de K no RS e em SC depende do grupo da cultura (Tabela 6.7), e a "
                    + "cultura desta amostra não é conhecida: cadastre a cultura do talhão ou ligue a amostra a ele.");
        }
        Optional<FieldCrop> crop = FieldCrop.match(context.crop());
        if (crop.isEmpty()) {
            return TableChoice.unavailable("A cultura \"" + context.crop().trim() + "\" não está entre as que a "
                    + "calculadora reconhece, e a classe de K no RS e em SC depende do grupo dela (Tabela 6.7).");
        }
        Integer group = POTASSIUM_GROUP.get(crop.get());
        if (group == null) {
            return TableChoice.unavailable(crop.get().getLabel() + " não está no Anexo 2 do Manual RS/SC, que dá o "
                    + "grupo de exigência em K de cada cultura.");
        }
        if (context.totalCec() == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_TOTAL_CEC);
        }
        return TableChoice.mehlich1Potassium(context, potassiumTable(group, cecColumn(context.totalCec())));
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.unavailable(InterpretationTexts.NO_CLASS_IN_MANUAL);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.unavailable(InterpretationTexts.NO_CLASS_IN_MANUAL);
    }

    /**
     * Tabelas 6.3 a 6.6: P por Mehlich-1, pelo grupo da cultura (Tabela 6.2 e Anexo 2) e pela
     * classe de argila; Mehlich-3 entra convertido pela equação do cap. 4.
     */
    @Override
    public TableChoice phosphorus(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        ReportedExtractor extractor = TableChoice.phosphorusExtractor(context);
        if (extractor != ReportedExtractor.MEHLICH_1 && extractor != ReportedExtractor.MEHLICH_3) {
            return TableChoice.unavailable(extractor == ReportedExtractor.UNKNOWN
                    ? InterpretationTexts.NO_PHOSPHORUS_EXTRACTOR
                    : InterpretationTexts.phosphorusOtherExtractor(extractor, "Mehlich-1 (ou Mehlich-3 convertido)"));
        }
        if (context.crop() == null || context.crop().isBlank()) {
            return TableChoice.unavailable("A classe de P no RS e em SC depende do grupo da cultura (Tabela 6.2), e "
                    + InterpretationTexts.NO_CROP);
        }
        Optional<FieldCrop> crop = FieldCrop.match(context.crop());
        Integer group = crop.map(PHOSPHORUS_GROUP::get).orElse(null);
        if (group == null) {
            return TableChoice.unavailable(crop.map(FieldCrop::getLabel).orElse("A cultura \"" + context.crop().trim()
                    + "\"") + " não está no Anexo 2 do Manual RS/SC com grupo de exigência em P: sem classe.");
        }
        if (group == 4) {
            return phosphorusValue(context, extractor, IRRIGATED_RICE_PHOSPHORUS);
        }
        BigDecimal clay = context.extended().clayPercent();
        if (clay == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_CLAY_FOR_PHOSPHORUS);
        }
        return phosphorusValue(context, extractor, phosphorusTable(group, clayClass(clay)));
    }

    /** Tabela 6.1, em %. */
    @Override
    public TableChoice organicMatter(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, ORGANIC_MATTER);
    }

    /**
     * Tabela 6.11. Para arroz irrigado, leguminosas, brássicas e liliáceas a nota 1 pede mais de
     * 10 mg/dm³: o teor crítico é o dobro do das demais culturas.
     */
    @Override
    public TableChoice sulfur(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        if (context.crop() == null || context.crop().isBlank()) {
            return TableChoice.unavailable("O teor crítico de S no RS e em SC muda com a cultura (nota da Tabela 6.11), "
                    + "e " + InterpretationTexts.NO_CROP);
        }
        Optional<FieldCrop> crop = FieldCrop.match(context.crop());
        if (crop.isEmpty()) {
            return TableChoice.unavailable("A cultura \"" + context.crop().trim() + "\" não está entre as que a "
                    + "calculadora reconhece, e o teor crítico de S depende dela (nota da Tabela 6.11).");
        }
        return HIGH_SULFUR_CROPS.contains(crop.get())
                ? TableChoice.use(SULFUR_DEMANDING, crop.get().getLabel()
                        + " está entre as culturas que pedem mais de 10 mg/dm³ de S (nota 1 da Tabela 6.11).")
                : TableChoice.use(SULFUR);
    }

    /** Tabela 6.12 (Cu, Zn, B e Mn). O Fe o manual trata só na recomendação do arroz irrigado. */
    @Override
    public TableChoice micronutrient(InterpretedAttribute attribute, InterpretationContext context) {
        InterpretationTable table = MICRONUTRIENTS.get(attribute);
        if (table == null) {
            return TableChoice.unavailable("O manual não classifica o Fe no solo: trata dele só na recomendação do "
                    + "arroz irrigado (Tabela 6.12, nota 1).");
        }
        return TableChoice.surfaceOnly(context, table, MICRONUTRIENT_EXTRACTORS);
    }

    /** Mehlich-3 vira equivalente Mehlich-1 por PM1 = PM3 / (2 - 0,02 x argila), nota 2 das Tabelas 6.3 a 6.5. */
    private static TableChoice phosphorusValue(InterpretationContext context, ReportedExtractor extractor,
            InterpretationTable table) {
        if (extractor == ReportedExtractor.MEHLICH_1) {
            return TableChoice.use(table);
        }
        BigDecimal clay = context.extended().clayPercent();
        if (clay == null) {
            return TableChoice.unavailable("O P por Mehlich-3 só vira equivalente Mehlich-1 com a argila, e o laudo não "
                    + "a traz.");
        }
        BigDecimal printed = context.extended().phosphorus();
        BigDecimal equivalent = printed.divide(BigDecimal.TWO.subtract(new BigDecimal("0.02").multiply(clay)),
                MathContext.DECIMAL64);
        return TableChoice.useValue(table, equivalent, "P por Mehlich-3 (" + InterpretationTexts.decimal(printed)
                + " mg/dm³) convertido em equivalente Mehlich-1 por PM1 = PM3 / (2 − 0,02 × argila), como o manual manda.");
    }

    /** Tabela 6.1 do manual: classe 1 acima de 60 %, 2 de 41 a 60, 3 de 21 a 40, 4 até 20. */
    private static int clayClass(BigDecimal clay) {
        if (clay.compareTo(new BigDecimal("60")) > 0) {
            return 1;
        }
        if (clay.compareTo(new BigDecimal("40")) > 0) {
            return 2;
        }
        return clay.compareTo(new BigDecimal("20")) > 0 ? 3 : 4;
    }

    private static InterpretationTable phosphorusTable(int group, int clayClass) {
        String[] ceilings = PHOSPHORUS_CEILINGS[group - 1][clayClass - 1];
        return InterpretationTable.of(BOOK + PHOSPHORUS_TABLE[group - 1] + " (Grupo " + group + ", classe de argila "
                + clayClass + ")", InterpretationUnit.MG_DM3, upTo(POTASSIUM_CLASSES[0], ceilings[0]),
                upTo(POTASSIUM_CLASSES[1], ceilings[1]), upTo(POTASSIUM_CLASSES[2], ceilings[2]),
                upTo(POTASSIUM_CLASSES[3], ceilings[3]), above(POTASSIUM_CLASSES[4]));
    }

    private static Map<FieldCrop, Integer> phosphorusGroups() {
        Map<FieldCrop, Integer> groups = new EnumMap<>(FieldCrop.class);
        groups.put(FieldCrop.POTATO, 1);
        for (FieldCrop crop : List.of(FieldCrop.SOYBEAN, FieldCrop.CORN, FieldCrop.WHEAT, FieldCrop.BEAN,
                FieldCrop.SORGHUM, FieldCrop.WHITE_OAT, FieldCrop.BLACK_OAT, FieldCrop.RYE, FieldCrop.BARLEY,
                FieldCrop.UPLAND_RICE, FieldCrop.SUNFLOWER, FieldCrop.PEANUT, FieldCrop.CANOLA, FieldCrop.TOMATO,
                FieldCrop.CITRUS, FieldCrop.BANANA, FieldCrop.GRAPE, FieldCrop.APPLE, FieldCrop.ALFALFA)) {
            groups.put(crop, 2);
        }
        for (FieldCrop crop : List.of(FieldCrop.CASSAVA, FieldCrop.SUGARCANE, FieldCrop.TOBACCO,
                FieldCrop.EUCALYPTUS, FieldCrop.YERBA_MATE)) {
            groups.put(crop, 3);
        }
        groups.put(FieldCrop.IRRIGATED_RICE, 4);
        return groups;
    }

    private static int cecColumn(BigDecimal totalCec) {
        for (int column = 0; column < CEC_CEILINGS.size(); column++) {
            if (totalCec.compareTo(CEC_CEILINGS.get(column)) <= 0) {
                return column;
            }
        }
        return CEC_CEILINGS.size();
    }

    private static InterpretationTable potassiumTable(int group, int column) {
        int[] ceilings = POTASSIUM_CEILINGS[group - 1][column];
        return InterpretationTable.of(
                BOOK + POTASSIUM_TABLE[group - 1] + " (Grupo " + group + ", " + CEC_COLUMNS[column] + ")",
                InterpretationUnit.MG_DM3,
                upTo(POTASSIUM_CLASSES[0], String.valueOf(ceilings[0])),
                upTo(POTASSIUM_CLASSES[1], String.valueOf(ceilings[1])),
                upTo(POTASSIUM_CLASSES[2], String.valueOf(ceilings[2])),
                upTo(POTASSIUM_CLASSES[3], String.valueOf(ceilings[3])),
                above(POTASSIUM_CLASSES[4]));
    }

    private static Map<FieldCrop, Integer> potassiumGroups() {
        Map<FieldCrop, Integer> groups = new EnumMap<>(FieldCrop.class);
        for (FieldCrop crop : List.of(FieldCrop.POTATO, FieldCrop.TOMATO)) {
            groups.put(crop, 1);
        }
        for (FieldCrop crop : List.of(FieldCrop.SOYBEAN, FieldCrop.CORN, FieldCrop.WHEAT, FieldCrop.BEAN,
                FieldCrop.SORGHUM, FieldCrop.WHITE_OAT, FieldCrop.BLACK_OAT, FieldCrop.RYE, FieldCrop.BARLEY,
                FieldCrop.UPLAND_RICE, FieldCrop.IRRIGATED_RICE, FieldCrop.SUNFLOWER, FieldCrop.PEANUT,
                FieldCrop.CANOLA, FieldCrop.CASSAVA, FieldCrop.CITRUS, FieldCrop.BANANA, FieldCrop.GRAPE,
                FieldCrop.APPLE, FieldCrop.ALFALFA)) {
            groups.put(crop, 2);
        }
        for (FieldCrop crop : List.of(FieldCrop.SUGARCANE, FieldCrop.TOBACCO, FieldCrop.EUCALYPTUS,
                FieldCrop.YERBA_MATE)) {
            groups.put(crop, 3);
        }
        return groups;
    }
}
