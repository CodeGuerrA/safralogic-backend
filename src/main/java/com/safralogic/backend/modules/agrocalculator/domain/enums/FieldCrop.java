package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import lombok.Getter;

/**
 * Culturas que a calculadora reconhece no cadastro do talhão, que é texto livre.
 *
 * O reconhecimento é exato depois de tirar acento, caixa, hífen e espaços repetidos: "aveia"
 * sozinha não vira aveia branca nem preta, porque o Boletim 100 dá alvos diferentes para cada
 * uma, e "arroz" sozinho não vira sequeiro nem irrigado. Cultura não reconhecida não preenche
 * nada — adivinhar a cultura seria pior que pedir o alvo ao agrônomo.
 *
 * O ciclo é o da Circular Técnica 32 (50 x argila para anuais, 75 x argila para perenes); fica
 * nulo quando a cultura não cabe em nenhum dos dois (cana e mandioca, semiperenes).
 */
@Getter
public enum FieldCrop {

    SOYBEAN("Soja", CropCycleType.ANNUAL, "soja"),
    CORN("Milho", CropCycleType.ANNUAL, "milho", "milho grao", "milho safrinha", "milho silagem",
            "milho para grao", "milho para graos", "milho para silagem"),
    WHEAT("Trigo", CropCycleType.ANNUAL, "trigo"),
    BEAN("Feijão", CropCycleType.ANNUAL, "feijao"),
    SORGHUM("Sorgo", CropCycleType.ANNUAL, "sorgo"),
    WHITE_OAT("Aveia branca", CropCycleType.ANNUAL, "aveia branca"),
    BLACK_OAT("Aveia preta", CropCycleType.ANNUAL, "aveia preta"),
    RYE("Centeio", CropCycleType.ANNUAL, "centeio"),
    BARLEY("Cevada", CropCycleType.ANNUAL, "cevada"),
    UPLAND_RICE("Arroz de sequeiro", CropCycleType.ANNUAL, "arroz de sequeiro", "arroz sequeiro"),
    IRRIGATED_RICE("Arroz irrigado", CropCycleType.ANNUAL, "arroz irrigado"),
    COTTON("Algodão", CropCycleType.ANNUAL, "algodao"),
    SUNFLOWER("Girassol", CropCycleType.ANNUAL, "girassol"),
    PEANUT("Amendoim", CropCycleType.ANNUAL, "amendoim"),
    CANOLA("Canola", CropCycleType.ANNUAL, "canola"),
    TOBACCO("Fumo", CropCycleType.ANNUAL, "fumo", "tabaco"),
    POTATO("Batata", CropCycleType.ANNUAL, "batata", "batata inglesa"),
    TOMATO("Tomate", CropCycleType.ANNUAL, "tomate"),
    SUGARCANE("Cana-de-açúcar", null, "cana", "cana de acucar"),
    CASSAVA("Mandioca", null, "mandioca", "aipim"),
    COFFEE("Café", CropCycleType.PERENNIAL, "cafe"),
    CITRUS("Citros", CropCycleType.PERENNIAL, "citros", "laranja", "laranjeira", "limao", "tangerina"),
    BANANA("Banana", CropCycleType.PERENNIAL, "banana", "bananeira"),
    GRAPE("Uva", CropCycleType.PERENNIAL, "uva", "videira"),
    APPLE("Maçã", CropCycleType.PERENNIAL, "maca", "macieira"),
    ALFALFA("Alfafa", CropCycleType.PERENNIAL, "alfafa"),
    EUCALYPTUS("Eucalipto", CropCycleType.PERENNIAL, "eucalipto"),
    YERBA_MATE("Erva-mate", CropCycleType.PERENNIAL, "erva mate");

    private static final Map<String, FieldCrop> BY_NAME = new HashMap<>();

    static {
        for (FieldCrop crop : values()) {
            for (String name : crop.names) {
                if (BY_NAME.put(name, crop) != null) {
                    throw new IllegalStateException("Nome de cultura repetido: " + name);
                }
            }
        }
    }

    private final String label;
    /** Ciclo da Circular Técnica 32; nulo nas semiperenes. */
    private final CropCycleType cycle;
    private final List<String> names;

    FieldCrop(String label, CropCycleType cycle, String... names) {
        this.label = label;
        this.cycle = cycle;
        this.names = List.of(names);
    }

    /** A cultura do texto do cadastro, ou vazio quando não é uma das reconhecidas. */
    public static Optional<FieldCrop> match(String text) {
        return text == null ? Optional.empty() : Optional.ofNullable(BY_NAME.get(normalize(text)));
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replace('-', ' ')
                .trim()
                .replaceAll("\\s+", " ");
    }
}
