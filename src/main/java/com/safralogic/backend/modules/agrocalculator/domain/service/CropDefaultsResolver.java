package com.safralogic.backend.modules.agrocalculator.domain.service;

import static java.util.Map.entry;

import java.util.Map;
import java.util.Set;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults.GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults.LimingTarget;

/**
 * Alvo da calagem e cultura do gesso a partir da cultura do talhão (CALC-09), uma tabela por
 * manual. Só entra valor que o manual afirma para a cultura; linha com condição (milho em SP)
 * ou ausente do manual volta com o motivo, e o agrônomo escolhe.
 *
 * Código direto em vez de uma estratégia por região: são quatro tabelas pequenas, que mudam
 * só quando o manual muda.
 */
public class CropDefaultsResolver {

    private static final String SOUTH_SOURCE = "Manual RS/SC, 2016, Tabela 5.1";
    private static final String SOUTH_ROTATION_NOTE =
            "Em rotação, o manual manda usar o pH de referência da cultura mais sensível (Tabela 5.1).";
    private static final String SAO_PAULO_SOURCE = "Boletim 100, IAC, 2. ed., 1996";
    private static final String CERRADO_SOURCE = "Circular Técnica 33, Embrapa Cerrados, 1996";
    private static final String MINAS_GERAIS_SOURCE = "5ª Aproximação, CFSEMG, 1999, Quadro 8.1";

    /* Manual RS/SC 2016, Tabela 5.1 (p. 68). Algodão e café não constam; camomila aparece em duas linhas. */
    private static final Map<FieldCrop, TargetPh> SOUTH_REFERENCE_PH = Map.ofEntries(
            entry(FieldCrop.APPLE, TargetPh.PH_6_5),
            entry(FieldCrop.ALFALFA, TargetPh.PH_6_5),
            entry(FieldCrop.SOYBEAN, TargetPh.PH_6_0),
            entry(FieldCrop.CORN, TargetPh.PH_6_0),
            entry(FieldCrop.WHEAT, TargetPh.PH_6_0),
            entry(FieldCrop.BEAN, TargetPh.PH_6_0),
            entry(FieldCrop.SORGHUM, TargetPh.PH_6_0),
            entry(FieldCrop.WHITE_OAT, TargetPh.PH_6_0),
            entry(FieldCrop.BLACK_OAT, TargetPh.PH_6_0),
            entry(FieldCrop.RYE, TargetPh.PH_6_0),
            entry(FieldCrop.BARLEY, TargetPh.PH_6_0),
            entry(FieldCrop.UPLAND_RICE, TargetPh.PH_6_0),
            entry(FieldCrop.SUNFLOWER, TargetPh.PH_6_0),
            entry(FieldCrop.PEANUT, TargetPh.PH_6_0),
            entry(FieldCrop.CANOLA, TargetPh.PH_6_0),
            entry(FieldCrop.TOBACCO, TargetPh.PH_6_0),
            entry(FieldCrop.TOMATO, TargetPh.PH_6_0),
            entry(FieldCrop.SUGARCANE, TargetPh.PH_6_0),
            entry(FieldCrop.CITRUS, TargetPh.PH_6_0),
            entry(FieldCrop.BANANA, TargetPh.PH_6_0),
            entry(FieldCrop.GRAPE, TargetPh.PH_6_0),
            entry(FieldCrop.POTATO, TargetPh.PH_5_5));
    /* Tabela 5.1, "Sem pH de referência": tolerantes à acidez. */
    private static final Set<FieldCrop> SOUTH_WITHOUT_REFERENCE =
            Set.of(FieldCrop.CASSAVA, FieldCrop.EUCALYPTUS, FieldCrop.YERBA_MATE);

    /* Boletim 100 (1996), item "Calagem" de cada cultura; só as linhas sem condição. */
    private static final Map<FieldCrop, Integer> SAO_PAULO_BASE_SATURATION = Map.ofEntries(
            entry(FieldCrop.UPLAND_RICE, 50), // 13.3
            entry(FieldCrop.IRRIGATED_RICE, 50), // 13.4
            entry(FieldCrop.WHITE_OAT, 70), // 13.5
            entry(FieldCrop.BLACK_OAT, 50), // 13.5
            entry(FieldCrop.RYE, 50), // 13.5
            entry(FieldCrop.BARLEY, 70), // 13.6
            entry(FieldCrop.COFFEE, 50), // 15.4, "da camada arável"
            entry(FieldCrop.COTTON, 70), // 16.3
            entry(FieldCrop.BANANA, 60), // 17.7
            entry(FieldCrop.CITRUS, 70), // 17.8
            entry(FieldCrop.TOMATO, 80), // 18.21 e 18.22
            entry(FieldCrop.BEAN, 70), // 19.5
            entry(FieldCrop.SOYBEAN, 60), // 19.12
            entry(FieldCrop.SUGARCANE, 60)); // 22.3
    private static final String SAO_PAULO_ORGANIC_MATTER_RULE =
            "O Boletim 100 indica V 70%, ou 50% em solos com matéria orgânica acima de 50 g/dm³: "
                    + "escolha pelo teor de MO do laudo.";
    private static final Map<FieldCrop, String> SAO_PAULO_CONDITIONAL = Map.of(
            FieldCrop.CORN, SAO_PAULO_ORGANIC_MATTER_RULE, // 13.7
            FieldCrop.SORGHUM, SAO_PAULO_ORGANIC_MATTER_RULE, // 13.11
            FieldCrop.WHEAT, "O Boletim 100 indica V 70% para o trigo, ou 60% para cultivares tolerantes "
                    + "à acidez (IAC-24, IAC-120): escolha pela cultivar."); // 13.12

    /* 5ª Aproximação, Quadro 8.1: a linha dá o Ve do método da saturação por bases e o mt e o X do outro. */
    private static final Map<FieldCrop, LimingCrop> MINAS_GERAIS_CROPS = Map.ofEntries(
            entry(FieldCrop.SOYBEAN, LimingCrop.BEAN_SOYBEAN_GREEN_MANURE),
            entry(FieldCrop.BEAN, LimingCrop.BEAN_SOYBEAN_GREEN_MANURE),
            entry(FieldCrop.CORN, LimingCrop.CORN_SORGHUM),
            entry(FieldCrop.SORGHUM, LimingCrop.CORN_SORGHUM),
            entry(FieldCrop.WHEAT, LimingCrop.WHEAT),
            entry(FieldCrop.UPLAND_RICE, LimingCrop.UPLAND_RICE),
            entry(FieldCrop.IRRIGATED_RICE, LimingCrop.IRRIGATED_RICE),
            entry(FieldCrop.COTTON, LimingCrop.COTTON),
            entry(FieldCrop.PEANUT, LimingCrop.PEANUT),
            entry(FieldCrop.TOBACCO, LimingCrop.TOBACCO),
            entry(FieldCrop.POTATO, LimingCrop.POTATO_SWEET_POTATO),
            entry(FieldCrop.TOMATO, LimingCrop.TOMATO_PEPPERS),
            entry(FieldCrop.SUGARCANE, LimingCrop.SUGARCANE),
            entry(FieldCrop.CASSAVA, LimingCrop.CASSAVA),
            entry(FieldCrop.COFFEE, LimingCrop.COFFEE),
            entry(FieldCrop.CITRUS, LimingCrop.CITRUS),
            entry(FieldCrop.BANANA, LimingCrop.BANANA),
            entry(FieldCrop.GRAPE, LimingCrop.GRAPE),
            entry(FieldCrop.APPLE, LimingCrop.TEMPERATE_FRUITS),
            entry(FieldCrop.ALFALFA, LimingCrop.PASTURE_LEUCAENA_ALFALFA),
            entry(FieldCrop.EUCALYPTUS, LimingCrop.EUCALYPTUS_PLANTATION));

    /* Boletim 100, item 6.4 (ver Boletim100GypsumCrop): as demais culturas seguem o critério geral. */
    private static final Map<FieldCrop, Boletim100GypsumCrop> BOLETIM_100_GYPSUM_CROPS = Map.of(
            FieldCrop.SUGARCANE, Boletim100GypsumCrop.SUGARCANE,
            FieldCrop.COFFEE, Boletim100GypsumCrop.COFFEE,
            FieldCrop.ALFALFA, Boletim100GypsumCrop.ALFALFA_GROUP_I_LEGUMES);

    public CropDefaults resolve(SoilRegion region, String cropText) {
        if (cropText == null || cropText.isBlank()) {
            return CropDefaults.unknown("O talhão não tem cultura cadastrada: escolha o alvo pelo manual.");
        }
        return FieldCrop.match(cropText)
                .map(crop -> resolveKnown(region, crop))
                .orElseGet(() -> CropDefaults.unknown("A cultura \"" + cropText.trim()
                        + "\" não está na tabela da calculadora: escolha o alvo pelo manual."));
    }

    private CropDefaults resolveKnown(SoilRegion region, FieldCrop crop) {
        LimingTarget liming = limingTarget(region, crop);
        String reason = liming == null ? limingReason(region, crop) : null;
        return new CropDefaults(crop, liming, reason, gypsum(crop));
    }

    private LimingTarget limingTarget(SoilRegion region, FieldCrop crop) {
        return switch (region) {
            case SOUTH -> SOUTH_REFERENCE_PH.containsKey(crop)
                    ? new LimingTarget(SOUTH_REFERENCE_PH.get(crop), null, null, SOUTH_SOURCE, SOUTH_ROTATION_NOTE)
                    : null;
            case SAO_PAULO -> SAO_PAULO_BASE_SATURATION.containsKey(crop)
                    ? new LimingTarget(null, SAO_PAULO_BASE_SATURATION.get(crop), null, SAO_PAULO_SOURCE, null)
                    : null;
            case CERRADO -> crop == FieldCrop.SOYBEAN
                    ? new LimingTarget(null, 50, null, CERRADO_SOURCE, null)
                    : null;
            case MINAS_GERAIS -> {
                LimingCrop row = MINAS_GERAIS_CROPS.get(crop);
                yield row == null ? null
                        : new LimingTarget(null, row.getTargetBaseSaturation(), row, MINAS_GERAIS_SOURCE, null);
            }
            case UNDEFINED -> null;
        };
    }

    private String limingReason(SoilRegion region, FieldCrop crop) {
        String name = crop.getLabel();
        return switch (region) {
            case SOUTH -> {
                if (crop == FieldCrop.IRRIGATED_RICE) {
                    yield "No arroz irrigado o pH de referência depende do sistema: 5,5 na semeadura em "
                            + "solo seco; sem referência no pré-germinado ou no transplante de mudas (Tabela 5.1).";
                }
                yield SOUTH_WITHOUT_REFERENCE.contains(crop)
                        ? "O Manual RS/SC não traz pH de referência para " + name + " (Tabela 5.1): a cultura "
                                + "tolera a acidez e o calcário entra para suprir Ca e Mg."
                        : name + " não consta na Tabela 5.1 do Manual RS/SC: escolha o pH pelo manual.";
            }
            case SAO_PAULO -> SAO_PAULO_CONDITIONAL.getOrDefault(crop,
                    "Sem V% conferido do Boletim 100 para " + name + ": escolha o V2 pelo manual.");
            case CERRADO -> "A Circular Técnica 33 (Embrapa Cerrados) afirma V 50% só para a soja: "
                    + "escolha o V2 de " + name + " pelo manual.";
            case MINAS_GERAIS -> name + " não consta no Quadro 8.1 da 5ª Aproximação: escolha o alvo pelo manual.";
            case UNDEFINED -> "Sem região de manual para a UF da fazenda: escolha o alvo pelo manual.";
        };
    }

    private GypsumCrop gypsum(FieldCrop crop) {
        Boletim100GypsumCrop boletim100Crop = BOLETIM_100_GYPSUM_CROPS.getOrDefault(crop, Boletim100GypsumCrop.GENERAL);
        if (crop.getCycle() == null) {
            return new GypsumCrop(null, crop.getLabel() + " é semiperene e a Circular Técnica 32 só separa "
                    + "culturas anuais e perenes: escolha o ciclo.", boletim100Crop);
        }
        return new GypsumCrop(crop.getCycle(), null, boletim100Crop);
    }
}
