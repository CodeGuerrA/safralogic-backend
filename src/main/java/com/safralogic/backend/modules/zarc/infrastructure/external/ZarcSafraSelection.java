package com.safralogic.backend.modules.zarc.infrastructure.external;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Escolhe, pelos nomes dos recursos CSV do catálogo, quais safras o sistema mantém: as 2 mais novas e o arquivo de
 * perenes. A ordem é pelo próprio nome ("Tábua de risco - Safra 2026/2027"), sem relógio: o catálogo é que diz qual
 * safra é nova. Nome fora do padrão e ano inválido (o segundo ano tem de ser o primeiro mais 1) são ignorados.
 */
final class ZarcSafraSelection {

    static final String PERENNIAL = "PERENE";
    static final int NEWEST_COUNT = 2;
    private static final Pattern SAFRA_NAME = Pattern.compile("Safra (\\d{4})/(\\d{4})");

    private ZarcSafraSelection() {
    }

    /**
     * As safras mais novas primeiro ("2026/2027", "2025/2026") e, se o catálogo tem, "PERENE" por último.
     * Sem nenhuma safra de ano reconhecível lança {@link ZarcSourceFormatException}: um catálogo estranho nunca pode
     * virar uma seleção só com perenes, porque a limpeza apagaria as safras de ano.
     */
    static List<String> select(Collection<String> csvResourceNames) {
        TreeSet<Integer> firstYears = new TreeSet<>();
        boolean hasPerennial = false;
        for (String name : csvResourceNames) {
            Matcher matcher = SAFRA_NAME.matcher(name);
            if (matcher.find() && Integer.parseInt(matcher.group(2)) == Integer.parseInt(matcher.group(1)) + 1) {
                firstYears.add(Integer.parseInt(matcher.group(1)));
            } else if (name.contains("Perene")) {
                hasPerennial = true;
            }
        }
        if (firstYears.isEmpty()) {
            throw new ZarcSourceFormatException("O catálogo do MAPA não tem nenhuma safra reconhecível");
        }
        List<String> safras = new ArrayList<>();
        firstYears.descendingSet().stream().limit(NEWEST_COUNT)
                .forEach(year -> safras.add(year + "/" + (year + 1)));
        if (hasPerennial) {
            safras.add(PERENNIAL);
        }
        return safras;
    }
}
