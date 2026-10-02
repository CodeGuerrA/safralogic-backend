package com.safralogic.backend.modules.agrocalculator.application.document;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Rótulos em pt-BR das chaves gravadas no snapshot, na ordem em que o documento as
 * mostra. É a única tradução das chaves técnicas: o PDF e o CSV leem daqui. O jsonb do
 * Postgres não guarda a ordem das chaves, então a ordem vem desta lista.
 */
final class SnapshotLabels {

    /** Como a unidade de um valor de entrada é descoberta. */
    enum UnitSource {
        NONE, FIXED, CATION_UNIT, SUBSURFACE_CALCIUM_UNIT, CLAY_UNIT
    }

    record InputLabel(String key, String label, UnitSource unitSource, String fixedUnit) {

        static InputLabel of(String key, String label) {
            return new InputLabel(key, label, UnitSource.NONE, null);
        }

        static InputLabel of(String key, String label, String unit) {
            return new InputLabel(key, label, UnitSource.FIXED, unit);
        }

        static InputLabel of(String key, String label, UnitSource unitSource) {
            return new InputLabel(key, label, unitSource, null);
        }
    }

    record ResultLabel(String path, String label, String unit) {
    }

    /** Teores da amostra: na raiz (índices, balanço) ou dentro de "sample" (calagem). */
    static final List<InputLabel> SAMPLE = List.of(
            InputLabel.of("calcium", "Cálcio (Ca)", UnitSource.CATION_UNIT),
            InputLabel.of("magnesium", "Magnésio (Mg)", UnitSource.CATION_UNIT),
            InputLabel.of("potassium", "Potássio (K)", UnitSource.CATION_UNIT),
            InputLabel.of("sodium", "Sódio (Na)", UnitSource.CATION_UNIT),
            InputLabel.of("aluminum", "Alumínio (Al)", UnitSource.CATION_UNIT),
            InputLabel.of("potentialAcidity", "Acidez potencial (H+Al)", UnitSource.CATION_UNIT));

    static final List<InputLabel> METHOD = List.of(
            InputLabel.of("smpIndex", "Índice SMP"),
            InputLabel.of("targetPh", "pH em água desejado"),
            InputLabel.of("organicMatterPercent", "Matéria orgânica (MO)", "%"),
            InputLabel.of("targetBaseSaturation", "Saturação desejada (V2)", "%"),
            InputLabel.of("remainingPhosphorus", "P-remanescente", "mg/L"),
            InputLabel.of("clayPercent", "Argila (0–20 cm)", "%"),
            InputLabel.of("clayContent", "Argila (20–40 cm)", UnitSource.CLAY_UNIT),
            InputLabel.of("crop", "Cultura"),
            InputLabel.of("cropCycleType", "Ciclo da cultura"),
            InputLabel.of("maxAluminumSaturation", "Saturação por Al tolerada (mt)", "%"),
            InputLabel.of("requiredCalciumMagnesium", "Ca+Mg exigido (X)", "cmolc/dm³"),
            InputLabel.of("subsurfaceAluminumSaturation", "Saturação por Al em 20–40 cm", "%"),
            InputLabel.of("subsurfaceCalcium", "Cálcio em 20–40 cm", UnitSource.SUBSURFACE_CALCIUM_UNIT),
            InputLabel.of("limestonePrnt", "PRNT do calcário", "%"),
            InputLabel.of("areaHectares", "Área", "ha"));

    static final List<InputLabel> APPLICATION = List.of(
            InputLabel.of("incorporationDepthCm", "Profundidade de incorporação (PF)", "cm"),
            InputLabel.of("coveredSurfacePercent", "Superfície coberta (SC)", "%"));

    static final List<InputLabel> PRICE = List.of(
            InputLabel.of("pricePerTon", "Preço do produto", "R$/t"),
            InputLabel.of("freightPerTon", "Frete", "R$/t"));

    /** Chaves que agrupam outras ou dão a unidade de outra: não viram linha. */
    static final Set<String> STRUCTURAL = Set.of("sample", "application", "price", "unit", "aluminumUnit",
            "clayUnit", "calciumUnit");

    /** Resultados que o produtor lê primeiro, na ordem do documento; os ausentes no método ficam de fora. */
    static final List<ResultLabel> RESULTS = List.of(
            new ResultLabel("recommendation", "Gesso", null),
            new ResultLabel("dosePerHectareTons", "Dose de calcário a aplicar", "t/ha"),
            new ResultLabel("totalTons", "Calcário para a área", "t"),
            new ResultLabel("lowBuffer.dosePerHectareTons", "Dose pela MO e pelo Al (solo pouco tamponado)", "t/ha"),
            new ResultLabel("dosePerHectareKg", "Dose de gesso a aplicar", "kg/ha"),
            new ResultLabel("totalKg", "Gesso para a área", "kg"),
            new ResultLabel("cost.deliveredPricePerTon", "Preço posto na propriedade", "R$/t"),
            new ResultLabel("cost.effectiveTonCost", "Custo da tonelada efetiva", "R$/t"),
            new ResultLabel("cost.costPerHectare", "Custo por hectare", "R$/ha"),
            new ResultLabel("cost.totalCost", "Custo do talhão", "R$"),
            new ResultLabel("sumOfBases", "Soma de bases (SB)", "cmolc/dm³"),
            new ResultLabel("effectiveCec", "CTC efetiva (t)", "cmolc/dm³"),
            new ResultLabel("totalCec", "CTC a pH 7,0 (T)", "cmolc/dm³"),
            new ResultLabel("baseSaturation", "Saturação por bases (V%)", "%"),
            new ResultLabel("aluminumSaturation", "Saturação por alumínio (m%)", "%"),
            new ResultLabel("aluminumSaturationClass", "Classe do m%", null),
            new ResultLabel("sodiumSaturation", "Saturação por sódio (PST)", "%"),
            new ResultLabel("sodiumSaturationClass", "Classe da PST", null));

    /** Indicadores do balanço de cátions (valor e interpretação), na ordem do visor. */
    static final List<ResultLabel> CATION_BALANCE = List.of(
            new ResultLabel("calciumMagnesiumRatio", "Relação Ca/Mg", null),
            new ResultLabel("calciumPotassiumRatio", "Relação Ca/K", null),
            new ResultLabel("magnesiumPotassiumRatio", "Relação Mg/K", null),
            new ResultLabel("calciumPlusMagnesiumPotassiumRatio", "Relação (Ca+Mg)/K", null),
            new ResultLabel("calciumSaturation", "Ca na CTC", "%"),
            new ResultLabel("magnesiumSaturation", "Mg na CTC", "%"),
            new ResultLabel("potassiumSaturation", "K na CTC", "%"),
            new ResultLabel("potassiumSaturationCerrado", "K na CTC (Cerrado, Tabela 5A)", "%"));

    /** Avisos e motivos gravados com o resultado. */
    static final List<String> NOTES = List.of("recommendationReason", "lowBufferWarning", "noTillWarning",
            "cropWarnings");

    static final Map<String, String> RECOMMENDATION = Map.of(
            "RECOMMENDED", "indicado",
            "NOT_RECOMMENDED", "não indicado",
            "UNDETERMINED", "indicação indefinida");

    static final Map<String, String> CYCLE = Map.of("ANNUAL", "anual", "PERENNIAL", "perene");

    private SnapshotLabels() {
    }

    static boolean isKnownInput(String key) {
        return STRUCTURAL.contains(key)
                || Stream.of(SAMPLE, METHOD, APPLICATION, PRICE).flatMap(List::stream)
                        .anyMatch(label -> label.key().equals(key));
    }
}
