package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * O nome curto de cada método de calagem, como aparece na escolha do método e como a pessoa o diz no chat, e o código
 * que o assistente pode mandar. Fonte única para a lista e para a leitura da escolha.
 */
public enum LimingMethodLabel {
    BASE_SATURATION(AgronomicMethod.LIMING_BASE_SATURATION, "Saturação por bases"),
    SMP(AgronomicMethod.LIMING_SMP_INDEX, "Índice SMP"),
    ALUMINUM_CALCIUM_MAGNESIUM(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM,
            "Neutralização do Al e elevação de Ca+Mg");

    private final AgronomicMethod method;
    private final String label;

    LimingMethodLabel(AgronomicMethod method, String label) {
        this.method = method;
        this.label = label;
    }

    /** O nome curto do método; {@code null} para o que não é de calagem. */
    public static String of(AgronomicMethod method) {
        return Arrays.stream(values()).filter(l -> l.method == method).map(l -> l.label).findFirst().orElse(null);
    }

    /**
     * O método pelo código ({@code BASE_SATURATION}, {@code SMP}, {@code ALUMINUM_CALCIUM_MAGNESIUM}) ou pelo nome
     * curto, aceitando o número da lista e a observação entre parênteses do botão ("1. Saturação por bases (padrão da
     * região)"). Vazio quando não reconhece.
     */
    public static Optional<AgronomicMethod> parse(String typed) {
        if (typed == null || typed.isBlank()) {
            return Optional.empty();
        }
        String key = normalize(typed.replaceAll("\\(.*\\)", "").replaceFirst("^\\s*\\d+\\s*[.)-]\\s*", ""));
        return Arrays.stream(values())
                .filter(l -> normalize(l.name()).equals(key) || normalize(l.label).equals(key))
                .map(l -> l.method).findFirst();
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[\\s_]+", " ").strip();
    }
}
