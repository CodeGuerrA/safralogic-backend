package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Os nomes que o sistema já conhece para o laudo (produtor e fazenda do talhão) e que precisam sumir antes da leitura
 * pelo modelo. O laboratório anota o nome do jeito dele ("Jose Pereira"), não como o cadastro guarda ("José Pereira
 * da Silva"), então cada nome vira também as formas curtas que um laudo imprime.
 *
 * @param phrases as formas a procurar, como texto; a comparação é por {@link #fold(String)}
 */
public record PersonalDataTerms(List<String> phrases) {

    /*
     * Abaixo de 5 letras o termo casa dentro de qualquer palavra do laudo ("Sol", "Ana"): cobriria texto à toa e,
     * pior, poderia fazer a página inteira virar imagem sem proteger ninguém.
     */
    public static final int MIN_FOLDED_LENGTH = 5;

    /** Prefixos genéricos de propriedade rural: o laudo costuma trazer só "Boa Vista", ou "Faz. Boa Vista". */
    private static final Pattern RURAL_PROPERTY_PREFIX = Pattern.compile(
            "(?iu)^(?:fazenda|faz\\.?|s[ií]tio|ch[aá]cara|est[aâ]ncia|granja|rancho|haras)\\s+");

    private static final Set<String> NAME_PARTICLES = Set.of("da", "de", "do", "das", "dos", "e");

    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{Nd}]");
    private static final Pattern COMBINING_MARK = Pattern.compile("\\p{M}");

    public PersonalDataTerms {
        phrases = List.copyOf(phrases);
    }

    public static PersonalDataTerms none() {
        return new PersonalDataTerms(List.of());
    }

    /**
     * @param personNames nomes de pessoa (o produtor): somam o primeiro com o segundo e com o último nome
     * @param placeNames  nomes de lugar (a fazenda): somam o nome sem o prefixo genérico
     */
    public static PersonalDataTerms of(Collection<String> personNames, Collection<String> placeNames) {
        Set<String> phrases = new LinkedHashSet<>();
        personNames.stream().filter(Objects::nonNull).map(String::strip).forEach(name -> {
            phrases.add(name);
            phrases.addAll(shortPersonForms(name));
        });
        placeNames.stream().filter(Objects::nonNull).map(String::strip).forEach(place -> {
            phrases.add(place);
            phrases.add(RURAL_PROPERTY_PREFIX.matcher(place).replaceFirst(""));
        });
        return new PersonalDataTerms(phrases.stream()
                .filter(phrase -> fold(phrase).length() >= MIN_FOLDED_LENGTH)
                .toList());
    }

    public boolean isEmpty() {
        return phrases.isEmpty();
    }

    /**
     * A forma de comparar: sem acento, sem caixa, sem espaço nem pontuação. O extrator de texto do PDF devolve fonte
     * de espaçamento largo como letras separadas ("JOS E PE RE IRA"), e o nome tem que casar do mesmo jeito.
     */
    public static String fold(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        String withoutMarks = COMBINING_MARK.matcher(decomposed).replaceAll("");
        return NOT_LETTER_OR_DIGIT.matcher(withoutMarks).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static List<String> shortPersonForms(String name) {
        List<String> words = Arrays.stream(name.split("\\s+"))
                .filter(word -> !NAME_PARTICLES.contains(word.toLowerCase(Locale.ROOT)))
                .toList();
        if (words.size() < 3) {
            return List.of();
        }
        String first = words.get(0);
        return List.of(first + " " + words.get(1), first + " " + words.get(words.size() - 1));
    }
}
