package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.PrintedContent;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilFertilityIndices;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilExtendedContents;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretationRequest;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.CerradoInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.InterpretationContext;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.MinasGeraisInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.RegionalInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.SaoPauloInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.SouthInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.service.interpretation.TableChoice;

/**
 * Classes de interpretação de uma camada pelo manual da região (INT-01): Ca, Mg, K, V% e m%.
 * Sem tabela para a região ou para a camada, o atributo sai NOT_AVAILABLE com o motivo — nunca
 * uma classe de outro manual. O que se assume (extrator do K, profundidade não informada, K
 * convertido de cmolc) sai escrito ao lado da classe.
 */
public class SoilInterpretationService {

    /** O subsolo começa em 20 cm: é onde as tabelas de 0 a 20 cm deixam de valer. */
    private static final int SUBSOIL_FROM_CM = 20;
    /**
     * 1 cmolc de K = 391 mg (39,1 g/mol, carga 1): o mesmo fator da extração do laudo
     * (ExchangeableCation, módulo soilanalysis), que este domínio não importa.
     */
    private static final BigDecimal POTASSIUM_MG_PER_CMOLC = new BigDecimal("391.0");
    private static final String UNKNOWN_DEPTH =
            "Profundidade não informada: usada a tabela da camada de 0 a 20 cm.";
    private static final String NO_REGION = "A UF da fazenda não é de uma região com manual na calculadora "
            + "(RS e SC, SP, MG ou Cerrado): não há tabela para classificar.";
    private static final String NO_INDEX_CONTENTS = "Falta Ca, Mg, K ou H+Al no laudo para calcular este índice.";

    private static final Map<SoilRegion, RegionalInterpretation> REGIONS = Map.of(
            SoilRegion.CERRADO, new CerradoInterpretation(),
            SoilRegion.MINAS_GERAIS, new MinasGeraisInterpretation(),
            SoilRegion.SAO_PAULO, new SaoPauloInterpretation(),
            SoilRegion.SOUTH, new SouthInterpretation());

    private final SoilFertilityIndicesCalculator indicesCalculator;

    public SoilInterpretationService(SoilFertilityIndicesCalculator indicesCalculator) {
        this.indicesCalculator = indicesCalculator;
    }

    public SoilInterpretation interpret(SoilInterpretationRequest request) {
        SoilFertilityIndices indices = indices(request);
        RegionalInterpretation regional = REGIONS.get(request.region());
        InterpretationContext context = new InterpretationContext(
                request.depthFromCm() != null && request.depthFromCm() >= SUBSOIL_FROM_CM,
                indices == null ? null : indices.totalCec(), request.crop(), request.extended());

        List<AttributeInterpretation> attributes = new ArrayList<>();
        for (InterpretedAttribute attribute : InterpretedAttribute.values()) {
            attributes.add(interpret(attribute, request, indices, regional, context));
        }
        return new SoilInterpretation(request.region(), regional == null ? null : regional.manual(), attributes);
    }

    private AttributeInterpretation interpret(InterpretedAttribute attribute, SoilInterpretationRequest request,
            SoilFertilityIndices indices, RegionalInterpretation regional, InterpretationContext context) {
        BigDecimal stored = stored(attribute, request, indices);
        InterpretationUnit storedUnit = storedUnit(attribute, request.extended());
        if (regional == null) {
            return AttributeInterpretation.notAvailable(attribute, stored, storedUnit, NO_REGION);
        }
        if (stored == null) {
            return AttributeInterpretation.notAvailable(attribute, null, storedUnit, missing(attribute, indices));
        }
        if (attribute == InterpretedAttribute.ORGANIC_MATTER && storedUnit == null) {
            return AttributeInterpretation.notAvailable(attribute, stored, null, "A unidade da MO não foi registrada "
                    + "(laudo lido antes de a leitura guardar a unidade): releia o laudo para classificar.");
        }
        TableChoice choice = switch (attribute) {
            case CALCIUM -> regional.calcium(context);
            case MAGNESIUM -> regional.magnesium(context);
            case POTASSIUM -> regional.potassium(context);
            case BASE_SATURATION -> regional.baseSaturation(context);
            case ALUMINUM_SATURATION -> regional.aluminumSaturation(context);
            case PHOSPHORUS -> regional.phosphorus(context);
            case ORGANIC_MATTER -> regional.organicMatter(context);
            case SULFUR -> regional.sulfur(context);
            case BORON, COPPER, IRON, MANGANESE, ZINC -> regional.micronutrient(attribute, context);
        };
        if (choice instanceof TableChoice.Unavailable unavailable) {
            // Sem classe, o teor ainda aparece como o laudo imprime (47 mg, não 0,1202 cmolc).
            PrintedContent print = request.printed().get(attribute);
            return print != null && print.value() != null && !isIndex(attribute)
                    ? AttributeInterpretation.notAvailable(attribute, print.value(), print.unit(), unavailable.reason())
                    : AttributeInterpretation.notAvailable(attribute, stored, storedUnit, unavailable.reason());
        }
        TableChoice.Use use = (TableChoice.Use) choice;
        List<String> assumptions = new ArrayList<>(use.assumptions());
        BigDecimal value;
        if (use.valueOverride() != null) {
            value = use.valueOverride();
        } else if (attribute == InterpretedAttribute.ORGANIC_MATTER) {
            value = organicMatterIn(stored, storedUnit, use.table().unit(), assumptions);
        } else if (isCation(attribute)) {
            value = inTableUnit(attribute, stored, use.table().unit(), request.printed(), assumptions);
        } else {
            value = stored;
        }
        if (request.depthFromCm() == null) {
            assumptions.add(UNKNOWN_DEPTH);
        }
        return AttributeInterpretation.available(attribute, value, use.table(), assumptions);
    }

    /** O teor como a camada guarda (cmolc/dm3) ou o índice já arredondado, como a tela mostra. */
    private static BigDecimal stored(InterpretedAttribute attribute, SoilInterpretationRequest request,
            SoilFertilityIndices indices) {
        return switch (attribute) {
            case CALCIUM -> request.calcium();
            case MAGNESIUM -> request.magnesium();
            case POTASSIUM -> request.potassium();
            case BASE_SATURATION -> indices == null ? null : indices.baseSaturation();
            case ALUMINUM_SATURATION -> indices == null ? null : indices.aluminumSaturation();
            case PHOSPHORUS -> request.extended().phosphorus();
            case ORGANIC_MATTER -> request.extended().organicMatter();
            case SULFUR -> request.extended().sulfur();
            case BORON -> request.extended().boron();
            case COPPER -> request.extended().copper();
            case IRON -> request.extended().iron();
            case MANGANESE -> request.extended().manganese();
            case ZINC -> request.extended().zinc();
        };
    }

    /** A unidade em que o valor guardado está: cmolc nos cátions, % nos índices, mg/dm³ em P, S e micros. */
    private static InterpretationUnit storedUnit(InterpretedAttribute attribute, SoilExtendedContents extended) {
        if (isIndex(attribute)) {
            return InterpretationUnit.PERCENT;
        }
        if (isCation(attribute)) {
            return InterpretationUnit.CMOLC_DM3;
        }
        return attribute == InterpretedAttribute.ORGANIC_MATTER ? extended.organicMatterUnit() : InterpretationUnit.MG_DM3;
    }

    private static boolean isCation(InterpretedAttribute attribute) {
        return attribute == InterpretedAttribute.CALCIUM || attribute == InterpretedAttribute.MAGNESIUM
                || attribute == InterpretedAttribute.POTASSIUM;
    }

    /**
     * A MO na unidade da tabela. % e g/dm³ são de volume (Boletim 100, item 3.2: 1 % = 10 g/dm³),
     * dag/kg e g/kg de massa (1 dag/kg = 10 g/kg): dentro da mesma base a conversão é exata; entre
     * bases supõe densidade 1 e a premissa sai escrita (decisão do Carlos, 30/09).
     */
    private static BigDecimal organicMatterIn(BigDecimal value, InterpretationUnit from, InterpretationUnit to,
            List<String> assumptions) {
        if (from == to) {
            return value;
        }
        BigDecimal converted = value.multiply(perHundred(to)).divide(perHundred(from));
        if (isVolumeBasis(from) != isVolumeBasis(to)) {
            assumptions.add("MO do laudo em " + from.getSymbol() + " (base de " + (isVolumeBasis(from) ? "volume" : "massa")
                    + ") comparada com a tabela em " + to.getSymbol() + " supondo densidade do solo 1: "
                    + decimal(value) + " " + from.getSymbol() + " = " + decimal(converted) + " " + to.getSymbol() + ".");
        }
        return converted;
    }

    /** % e dag/kg são partes por cem; g/dm³ e g/kg, por mil. */
    private static BigDecimal perHundred(InterpretationUnit unit) {
        return unit == InterpretationUnit.PERCENT || unit == InterpretationUnit.DAG_KG ? BigDecimal.ONE : BigDecimal.TEN;
    }

    private static boolean isVolumeBasis(InterpretationUnit unit) {
        return unit == InterpretationUnit.PERCENT || unit == InterpretationUnit.G_DM3;
    }

    private static boolean isIndex(InterpretedAttribute attribute) {
        return attribute == InterpretedAttribute.BASE_SATURATION || attribute == InterpretedAttribute.ALUMINUM_SATURATION;
    }

    private static String missing(InterpretedAttribute attribute, SoilFertilityIndices indices) {
        return switch (attribute) {
            case CALCIUM -> "O laudo não traz o cálcio.";
            case MAGNESIUM -> "O laudo não traz o magnésio.";
            case POTASSIUM -> "O laudo não traz o potássio.";
            case BASE_SATURATION -> NO_INDEX_CONTENTS;
            case ALUMINUM_SATURATION -> indices == null
                    ? NO_INDEX_CONTENTS
                    : "O laudo não traz o Al trocável para calcular o m%.";
            case PHOSPHORUS -> "O laudo não traz o fósforo.";
            case ORGANIC_MATTER -> "O laudo não traz a matéria orgânica.";
            case SULFUR -> "O laudo não traz o enxofre em mg/dm³.";
            case BORON, COPPER, IRON, MANGANESE, ZINC -> "O laudo não traz este micronutriente em mg/dm³.";
        };
    }

    /**
     * O teor na unidade da tabela: o número impresso quando o laudo já o traz nela; senão a
     * conversão do guardado, exata entre cmolc e mmolc e anotada quando vira mg de K.
     */
    private static BigDecimal inTableUnit(InterpretedAttribute attribute, BigDecimal cmolc, InterpretationUnit unit,
            Map<InterpretedAttribute, PrintedContent> printed, List<String> assumptions) {
        PrintedContent print = printed.get(attribute);
        if (print != null && print.unit() == unit && print.value() != null) {
            return print.value();
        }
        return switch (unit) {
            case CMOLC_DM3 -> cmolc;
            case MMOLC_DM3 -> CationUnit.MMOLC_DM3.fromCmolcPerDm3(cmolc);
            case MG_DM3 -> {
                assumptions.add("K convertido de " + decimal(cmolc) + " cmolc/dm³ para mg/dm³ (1 cmolc = 391 mg de "
                        + "K): o laudo não imprimiu o K em mg/dm³.");
                yield cmolc.multiply(POTASSIUM_MG_PER_CMOLC);
            }
            default -> throw new IllegalStateException("Teor de " + attribute + " não se compara em " + unit);
        };
    }

    /** V%, m% e T como os índices mostram; nulos quando falta teor ou a CTC dá zero. */
    private SoilFertilityIndices indices(SoilInterpretationRequest request) {
        if (request.calcium() == null || request.magnesium() == null || request.potassium() == null
                || request.potentialAcidity() == null) {
            return null;
        }
        SoilSample sample = new SoilSample(request.calcium(), request.magnesium(), request.potassium(),
                request.sodium(), request.aluminum(), request.potentialAcidity(), CationUnit.CMOLC_DM3);
        return sample.totalCec().signum() == 0 ? null : indicesCalculator.calculate(sample);
    }

    private static String decimal(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
