package com.safralogic.backend.modules.zarc.domain.model;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Culturas do ZARC que o sistema importa e consulta. O código é o Cod_Cultura da Tábua de Risco do MAPA;
 * o nome é o Nome_cultura da própria tábua.
 *
 * A cultura do talhão é texto livre, então {@link #resolve(String)} a reconhece por palavra. Quando o texto não
 * diz a safra ("Milho", "Feijão") devolve as duas variantes e o técnico escolhe na tela. Cultura que não está
 * aqui fica sem janela, nunca com a de outra.
 */
public enum ZarcCrop {
    SOYBEAN("12016720000011", "Soja", "soja"),
    CORN_FIRST_CROP("12015080000011", "Milho 1ª Safra", "milho"),
    CORN_SECOND_CROP("12015080000021", "Milho 2ª Safra", "milho"),
    BEAN_FIRST_CROP("12013560000011", "Feijão", "feijao"),
    BEAN_SECOND_CROP("12013560000021", "Feijão 2ª Safra", "feijao"),
    WHEAT("12017100000031", "Trigo", "trigo"),
    COTTON("12010560176011", "Algodão Herbáceo", "algodao"),
    RICE("12010900000011", "Arroz", "arroz"),
    /** Café: o ZARC publica a janela de implantação da lavoura, que é o plantio da muda. */
    COFFEE_ARABICA("13121580048001", "Café Arábica Implantação", "cafe", "arabica"),
    COFFEE_ROBUSTA("13121580260001", "Café Canéfora Implantação", "cafe", "conilon|canefora|robusta");

    private final String code;
    private final String zarcName;
    private final String keyword;
    /** Expressão que, presente no texto, escolhe esta variante entre as de mesma palavra; nula se não há. */
    private final String qualifier;

    ZarcCrop(String code, String zarcName, String keyword) {
        this(code, zarcName, keyword, null);
    }

    ZarcCrop(String code, String zarcName, String keyword, String qualifier) {
        this.code = code;
        this.zarcName = zarcName;
        this.keyword = keyword;
        this.qualifier = qualifier;
    }

    public String code() {
        return code;
    }

    public String zarcName() {
        return zarcName;
    }

    /** Cultura perene: a tábua dela está no arquivo de perenes, sem safra. */
    public boolean isPerennial() {
        return this == COFFEE_ARABICA || this == COFFEE_ROBUSTA;
    }

    private boolean isSecondCrop() {
        return this == CORN_SECOND_CROP || this == BEAN_SECOND_CROP;
    }

    public static Optional<ZarcCrop> fromCode(String code) {
        return Arrays.stream(values()).filter(crop -> crop.code.equals(code)).findFirst();
    }

    /**
     * As culturas do ZARC que o texto do talhão pode ser. Vazio quando não reconhece nenhuma. "2ª", "segunda" ou
     * "safrinha" no texto restringem à 2ª safra; "1ª" ou "primeira", à 1ª.
     */
    public static List<ZarcCrop> resolve(String text) {
        String normalized = normalize(text);
        List<ZarcCrop> matches = new ArrayList<>();
        for (ZarcCrop crop : values()) {
            if (normalized.contains(crop.keyword)) {
                matches.add(crop);
            }
        }
        boolean wantsSecond = normalized.matches(".*(2a|2º|2 safra|segunda|safrinha).*");
        boolean wantsFirst = normalized.matches(".*(1a|1º|1 safra|primeira).*");
        if (matches.size() > 1 && wantsSecond != wantsFirst) {
            matches.removeIf(crop -> crop.isSecondCrop() != wantsSecond);
        }
        List<ZarcCrop> qualified = matches.stream()
                .filter(crop -> crop.qualifier != null && normalized.matches(".*(" + crop.qualifier + ").*"))
                .toList();
        return qualified.isEmpty() ? matches : qualified;
    }

    /** Minúsculas e sem acento, com "ª" tratado como "a": a chave de comparação de cultura e de município. */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text.trim().toLowerCase(Locale.ROOT).replace("ª", "a"),
                Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "");
    }
}
