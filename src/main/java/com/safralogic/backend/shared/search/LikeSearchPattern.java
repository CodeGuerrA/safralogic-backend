package com.safralogic.backend.shared.search;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Monta o padrão do LIKE das buscas por texto: minúsculas e sem acento (o mesmo que as consultas fazem com a
 * coluna por translate()), com % e _ valendo como letra. O texto do usuário só vira parâmetro, nunca parte do SQL.
 * Uma fonte só para os módulos que buscam por nome (relatórios, talhões, safras): a regra de normalização não
 * pode divergir entre quem monta o padrão e quem compara a coluna.
 */
public final class LikeSearchPattern {

    /** Pares do translate(): cada letra acentuada vira a sua base (a coluna já passa por lower()). */
    public static final String ACCENTS = "áàâãäéèêëíìîïóòôõöúùûüçñ";
    public static final String PLAIN = "aaaaaeeeeiiiiooooouuuucn";

    /** O caractere de escape do ESCAPE das consultas; "\\" ficaria ambíguo dentro da string literal do HQL. */
    private static final char ESCAPE = '!';

    private LikeSearchPattern() {
    }

    public static String of(String term) {
        String plain = Normalizer.normalize(term.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        String escaped = plain.replace("!", ESCAPE + "!").replace("%", ESCAPE + "%").replace("_", ESCAPE + "_");
        return "%" + escaped + "%";
    }
}
