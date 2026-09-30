package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.below;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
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
        return TableChoice.use(potassiumTable(group, cecColumn(context.totalCec())), InterpretationTexts.MEHLICH_1);
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.unavailable(InterpretationTexts.NO_CLASS_IN_MANUAL);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.unavailable(InterpretationTexts.NO_CLASS_IN_MANUAL);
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
