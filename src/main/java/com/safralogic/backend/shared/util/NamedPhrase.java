package com.safralogic.backend.shared.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A frase com o nome de um cadastro, sem repetir o substantivo: "no talhão" + "Talhão 01" vira "no Talhão 01", e
 * "no talhão" + "Norte" fica "no talhão Norte". Muita gente batiza o talhão de "Talhão 01" e a fazenda de "Fazenda Boa
 * Vista"; a concatenação crua mostrava "no talhão Talhão 01" (chat, 07/12). Compara sem acento e sem caixa, e só a
 * palavra inteira ("Talhãozinho" mantém o substantivo). Fonte única para o chat e para a calculadora.
 */
public final class NamedPhrase {

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    private NamedPhrase() {
    }

    /**
     * @param phrase o substantivo com o que vier antes, como "no talhão", "O talhão" ou "Talhão"
     * @param name   o nome do cadastro; sem ele, fica só a frase
     */
    public static String of(String phrase, String name) {
        if (name == null || name.isBlank()) {
            return phrase;
        }
        String lead = lead(phrase, name);
        return lead.isEmpty() ? name.strip() : lead + " " + name.strip();
    }

    /** O que vai antes do nome: a frase inteira, ou só o que antecede o substantivo quando o nome já começa com ele. */
    public static String lead(String phrase, String name) {
        int space = phrase.lastIndexOf(' ');
        String noun = fold(phrase.substring(space + 1));
        String folded = fold(name);
        boolean repeats = folded.equals(noun) || folded.startsWith(noun + " ");
        return repeats ? phrase.substring(0, Math.max(0, space)) : phrase;
    }

    private static String fold(String text) {
        if (text == null) {
            return "";
        }
        return ACCENTS.matcher(Normalizer.normalize(text.strip(), Normalizer.Form.NFD)).replaceAll("")
                .toLowerCase(Locale.ROOT);
    }
}
