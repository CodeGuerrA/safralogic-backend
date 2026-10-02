package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;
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

    private static final String SULFUR_EXTRACTOR = "Considera S extraído com fosfato de cálcio 0,01 mol/L, o "
            + "extrator do Boletim 100: o laudo não informa o extrator.";
    private static final String MICRONUTRIENT_EXTRACTORS = "Considera B por água quente e Cu, Fe, Mn e Zn por DTPA, "
            + "os extratores do Quadro 4.4: o laudo não informa o extrator.";
    private static final InterpretationTable SULFUR = InterpretationTable.of(BOOK + "Quadro 4.3",
            InterpretationUnit.MG_DM3, upTo("Baixo", "4"), upTo("Médio", "10"), above("Alto"));
    private static final Map<InterpretedAttribute, InterpretationTable> MICRONUTRIENTS = Map.of(
            InterpretedAttribute.BORON, micronutrient("B, água quente", "0.20", "0.60"),
            InterpretedAttribute.COPPER, micronutrient("Cu, DTPA", "0.2", "0.8"),
            InterpretedAttribute.IRON, micronutrient("Fe, DTPA", "4", "12"),
            InterpretedAttribute.MANGANESE, micronutrient("Mn, DTPA", "1.2", "5.0"),
            InterpretedAttribute.ZINC, micronutrient("Zn, DTPA", "0.5", "1.2"));
    /** Quadro 4.1, P resina, por grupo de cultura. */
    private static final InterpretationTable FORESTRY = phosphorus("florestais", "2", "5", "8", "16");
    private static final InterpretationTable PERENNIAL = phosphorus("perenes", "5", "12", "30", "60");
    private static final InterpretationTable ANNUAL = phosphorus("anuais", "6", "15", "40", "80");
    private static final InterpretationTable VEGETABLE = phosphorus("hortaliças", "10", "25", "60", "120");
    /** Só as culturas cujo grupo é claro; cana, mandioca, alfafa e erva-mate ficam de fora. */
    private static final Map<FieldCrop, InterpretationTable> PHOSPHORUS_BY_CROP = phosphorusByCrop();

    private static InterpretationTable phosphorus(String group, String veryLow, String low, String medium,
            String high) {
        return InterpretationTable.of(BOOK + "Quadro 4.1 (P resina, " + group + ")", InterpretationUnit.MG_DM3,
                upTo("Muito baixo", veryLow), upTo("Baixo", low), upTo("Médio", medium), upTo("Alto", high),
                above("Muito alto"));
    }

    private static InterpretationTable micronutrient(String label, String low, String medium) {
        return InterpretationTable.of(BOOK + "Quadro 4.4 (" + label + ")", InterpretationUnit.MG_DM3,
                upTo("Baixo", low), upTo("Médio", medium), above("Alto"));
    }

    private static Map<FieldCrop, InterpretationTable> phosphorusByCrop() {
        Map<FieldCrop, InterpretationTable> groups = new EnumMap<>(FieldCrop.class);
        for (FieldCrop crop : List.of(FieldCrop.SOYBEAN, FieldCrop.CORN, FieldCrop.WHEAT, FieldCrop.BEAN,
                FieldCrop.SORGHUM, FieldCrop.WHITE_OAT, FieldCrop.BLACK_OAT, FieldCrop.RYE, FieldCrop.BARLEY,
                FieldCrop.UPLAND_RICE, FieldCrop.IRRIGATED_RICE, FieldCrop.COTTON, FieldCrop.SUNFLOWER,
                FieldCrop.PEANUT, FieldCrop.CANOLA, FieldCrop.TOBACCO)) {
            groups.put(crop, ANNUAL);
        }
        for (FieldCrop crop : List.of(FieldCrop.COFFEE, FieldCrop.CITRUS, FieldCrop.BANANA, FieldCrop.GRAPE,
                FieldCrop.APPLE)) {
            groups.put(crop, PERENNIAL);
        }
        groups.put(FieldCrop.POTATO, VEGETABLE);
        groups.put(FieldCrop.TOMATO, VEGETABLE);
        groups.put(FieldCrop.EUCALYPTUS, FORESTRY);
        return groups;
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

    /** Quadro 4.1: P por resina, com os limites do grupo da cultura. */
    @Override
    public TableChoice phosphorus(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        ReportedExtractor extractor = TableChoice.phosphorusExtractor(context);
        if (extractor != ReportedExtractor.RESIN) {
            return TableChoice.unavailable(extractor == ReportedExtractor.UNKNOWN
                    ? InterpretationTexts.NO_PHOSPHORUS_EXTRACTOR
                    : InterpretationTexts.phosphorusOtherExtractor(extractor, "resina"));
        }
        if (context.crop() == null || context.crop().isBlank()) {
            return TableChoice.unavailable("A classe de P do Boletim 100 depende do grupo da cultura (florestais, "
                    + "perenes, anuais ou hortaliças), e " + InterpretationTexts.NO_CROP);
        }
        Optional<FieldCrop> crop = FieldCrop.match(context.crop());
        InterpretationTable table = crop.map(PHOSPHORUS_BY_CROP::get).orElse(null);
        if (table == null) {
            return TableChoice.unavailable("A cultura \"" + context.crop().trim() + "\" não cai sem dúvida em um dos "
                    + "quatro grupos do Quadro 4.1 (florestais, perenes, anuais ou hortaliças): sem classe de P.");
        }
        return TableChoice.use(table);
    }

    @Override
    public TableChoice organicMatter(InterpretationContext context) {
        return TableChoice.unavailable("O Boletim 100 não classifica a MO: usa o teor só como indicação de textura "
                + "(item 4.6).");
    }

    /** Quadro 4.3, extrator fosfato de cálcio 0,01 mol/L. */
    @Override
    public TableChoice sulfur(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, SULFUR, SULFUR_EXTRACTOR);
    }

    /** Quadro 4.4: B por água quente, Cu, Fe, Mn e Zn por DTPA. */
    @Override
    public TableChoice micronutrient(InterpretedAttribute attribute, InterpretationContext context) {
        return TableChoice.surfaceOnly(context, MICRONUTRIENTS.get(attribute), MICRONUTRIENT_EXTRACTORS);
    }
}
