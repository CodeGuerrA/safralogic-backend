package com.safralogic.backend.modules.ai.application.task;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A limpeza única do texto de uma tarefa em espera, que vem do modelo a partir de falas da conversa: serve à nota
 * que o especialista relê ({@code ResumeContext}) e ao evento que a pessoa vê ({@code SuspendedTaskEvents}), para
 * a regra não se separar. O texto sai sem as marcas do bloco de dados, numa linha só e com no máximo
 * {@link #FIELD_LIMIT} caracteres.
 *
 * <p>
 * Antes de procurar as marcas, o texto é normalizado, porque o regex sozinho não vê variantes que o modelo lê do
 * mesmo jeito: Unicode NFKC (o {@code <} de largura total vira {@code <}, o espaço rígido vira espaço), sem
 * caracteres de formato invisíveis (categoria Cf, como o espaço de largura zero) e com as entidades de {@code <},
 * {@code >} e {@code &} decodificadas (também as repetidas, como {@code &amp;lt;}).
 */
public final class TaskText {

    /** O máximo de caracteres de cada campo. */
    public static final int FIELD_LIMIT = 120;

    /** O que pode separar os símbolos da marca: espaço, separador, controle ou caractere de formato. */
    private static final String GAP = "[\\s\\p{Z}\\p{Cc}\\p{Cf}]";
    private static final Pattern BLOCK_TAGS = Pattern.compile(
            "(?iU)<" + GAP + "*/?" + GAP + "*suspended" + GAP + "*[-_]?" + GAP + "*task" + GAP + "*>");
    private static final Pattern FORMAT_CHARACTERS = Pattern.compile("\\p{Cf}");
    private static final Pattern LESS_THAN = Pattern.compile("(?i)&(?:lt|#0*60|#x0*3c);");
    private static final Pattern GREATER_THAN = Pattern.compile("(?i)&(?:gt|#0*62|#x0*3e);");
    private static final Pattern AMPERSAND = Pattern.compile("(?i)&(?:amp|#0*38|#x0*26);");
    private static final Pattern WHITESPACE = Pattern.compile("(?U)[\\s\\p{Z}\\p{Cc}]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}");

    private TaskText() {
    }

    /** O campo sem as marcas do bloco, numa linha só (um valor não forja outra linha) e com no máximo 120 caracteres. */
    public static String line(String raw) {
        String clean = raw == null ? "" : raw;
        String before;
        do {
            before = clean;
            clean = Normalizer.normalize(clean, Normalizer.Form.NFKC);
            clean = FORMAT_CHARACTERS.matcher(clean).replaceAll("");
            clean = LESS_THAN.matcher(clean).replaceAll("<");
            clean = GREATER_THAN.matcher(clean).replaceAll(">");
            clean = AMPERSAND.matcher(clean).replaceAll("&");
            clean = WHITESPACE.matcher(clean).replaceAll(" ").strip();
            clean = BLOCK_TAGS.matcher(clean).replaceAll("");
        } while (!clean.equals(before));
        if (clean.length() <= FIELD_LIMIT) {
            return clean;
        }
        int cut = FIELD_LIMIT - 1;
        // Não corta no meio de um par substituto (emoji): recua um caractere.
        if (Character.isHighSurrogate(clean.charAt(cut - 1))) {
            cut--;
        }
        return clean.substring(0, cut) + "…";
    }

    /**
     * A forma de comparar dois textos da tarefa: a {@link #line} sem acento e em minúsculas, para "Mês" e "mes" ou
     * "Talhão 01" e "talhao 01" contarem como o mesmo.
     */
    public static String key(String raw) {
        String decomposed = Normalizer.normalize(line(raw), Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
