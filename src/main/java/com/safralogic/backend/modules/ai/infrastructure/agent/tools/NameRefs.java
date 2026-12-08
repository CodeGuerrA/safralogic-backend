package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import com.safralogic.backend.shared.util.NamedPhrase;

/**
 * Referência por nome com rótulo único, para o clique numa escolha nunca voltar à mesma lista.
 *
 * <p>
 * Nenhum nome é único no banco. Quando dois registros têm o mesmo nome, o rótulo ganha o que os diferencia, na
 * ordem dos {@code details} ("Talhão 1, fazenda Boa Vista"; se ainda repetir, "Talhão 1, fazenda Boa Vista, 12,5
 * ha") e, em último caso, a posição ("..., 2º da lista"). Todo rótulo de uma opção é único e nunca vazio, e a
 * ferramenta aceita o mesmo texto de volta: {@link #find} recalcula os rótulos do grupo de mesmo nome e escolhe
 * o registro cujo rótulo é o texto digitado. Só entra o que a busca do dono devolve, então um rótulo forjado
 * não alcança registro de outra pessoa.
 */
public final class NameRefs {

    private NameRefs() {
    }

    /**
     * @param found      o registro único, ou nulo
     * @param candidates quando não há um só: os registros que bateram com o nome (vazio se nenhum)
     */
    public record Lookup<T>(T found, List<T> candidates) {
    }

    /** Nome que a pessoa não disse: nulo ou em branco. Fonte única dessa regra nas ferramentas. */
    public static boolean isMissing(String text) {
        return text == null || text.isBlank();
    }

    /**
     * @param only   o único registro da pessoa, quando ela tem só um; nulo nos outros casos
     * @param message o aviso (nenhum registro) ou a pergunta (vários); nulo quando há um só
     * @param labels  as opções para a pergunta, até {@link Choices#MAX_SUGGESTIONS}; vazio nos outros casos
     */
    public record Missing<T>(T only, String message, List<String> labels) {
    }

    /**
     * A pessoa não disse o registro: com um só, é ele; sem nenhum, o aviso; com vários, a pergunta e até
     * {@link Choices#MAX_SUGGESTIONS} rótulos. Nunca casa "tudo" por engano.
     *
     * @param own    os registros da pessoa
     * @param none   o aviso de que não há nenhum
     * @param ask    a pergunta quando há vários
     * @param labels leva os registros aos rótulos únicos das opções
     */
    public static <T> Missing<T> whenMissing(List<T> own, String none, String ask,
            Function<List<T>, List<String>> labels) {
        if (own.isEmpty()) {
            return new Missing<>(null, none, List.of());
        }
        if (own.size() == 1) {
            return new Missing<>(own.get(0), null, List.of());
        }
        return new Missing<>(null, ask, labels.apply(own.stream().limit(Choices.MAX_SUGGESTIONS).toList()));
    }

    /**
     * @param search  a busca parcial por nome, só entre os registros do dono
     * @param details trechos que diferenciam, do mais reconhecível ao menos; vazio ou nulo é ignorado
     */
    public static <T> Lookup<T> find(String typed, Function<String, List<T>> search, Function<T, String> name,
            Function<T, Long> id, List<Function<T, String>> details) {
        String text = isMissing(typed) ? "" : unquoted(typed);

        // 1. O texto é o rótulo de uma das opções que mostramos? Recalcula o grupo de mesmo nome.
        List<T> byLabel = new ArrayList<>();
        for (String base : basesOf(text)) {
            List<T> group = search.apply(base).stream().filter(item -> sameName(name.apply(item), base)).toList();
            Map<T, String> labels = labels(group, name, id, details);
            group.stream().filter(item -> fold(labels.get(item)).equals(fold(text))).forEach(byLabel::add);
            if (!byLabel.isEmpty()) {
                break;
            }
        }
        if (byLabel.size() == 1) {
            return new Lookup<>(byLabel.get(0), List.of());
        }

        // 2. Busca pelo nome: um só, ou o nome exato, ou várias opções para escolher.
        List<T> matches = search.apply(text);
        if (matches.size() > 1) {
            List<T> exact = matches.stream().filter(item -> sameName(name.apply(item), text)).toList();
            if (!exact.isEmpty()) {
                matches = exact;
            }
        }
        return matches.size() == 1 ? new Lookup<>(matches.get(0), List.of()) : new Lookup<>(null, matches);
    }

    /** Os rótulos das opções, na ordem da lista; os grupos de mesmo nome são desempatados como em {@link #find}. */
    public static <T> List<String> labelList(List<T> items, Function<T, String> name, Function<T, Long> id,
            List<Function<T, String>> details) {
        Map<T, String> labels = labels(items, name, id, details);
        return items.stream().map(labels::get).toList();
    }

    /** O rótulo de um registro entre os de mesmo nome que a busca devolve. */
    public static <T> String labelOf(T item, Function<String, List<T>> search, Function<T, String> name,
            Function<T, Long> id, List<Function<T, String>> details) {
        String itemName = name.apply(item);
        List<T> group = search.apply(itemName).stream().filter(other -> sameName(name.apply(other), itemName))
                .toList();
        Map<T, String> labels = labels(group, name, id, details);
        for (T other : group) {
            if (Objects.equals(id.apply(other), id.apply(item))) {
                return labels.get(other);
            }
        }
        return itemName;
    }

    static <T> Map<T, String> labels(List<T> items, Function<T, String> name, Function<T, Long> id,
            List<Function<T, String>> details) {
        Map<T, String> result = new IdentityHashMap<>();
        Map<String, List<T>> groups = new LinkedHashMap<>();
        for (T item : items) {
            groups.computeIfAbsent(key(name.apply(item)), k -> new ArrayList<>()).add(item);
        }
        for (List<T> group : groups.values()) {
            if (group.size() == 1) {
                result.put(group.get(0), name.apply(group.get(0)).strip());
                continue;
            }
            List<T> ordered = new ArrayList<>(group);
            ordered.sort(Comparator.comparing(id, Comparator.nullsLast(Comparator.naturalOrder())));
            Map<T, String> chosen = null;
            for (int depth = 1; depth <= details.size() && chosen == null; depth++) {
                Map<T, String> attempt = withDetails(ordered, name, details, depth);
                if (attempt.values().stream().distinct().count() == ordered.size()) {
                    chosen = attempt;
                }
            }
            if (chosen == null) {
                chosen = withPosition(withDetails(ordered, name, details, details.size()), ordered);
            }
            result.putAll(chosen);
        }
        return result;
    }

    private static <T> Map<T, String> withDetails(List<T> ordered, Function<T, String> name,
            List<Function<T, String>> details, int depth) {
        Map<T, String> labels = new IdentityHashMap<>();
        for (T item : ordered) {
            StringBuilder label = new StringBuilder(name.apply(item).strip());
            for (int i = 0; i < depth; i++) {
                String fragment = details.get(i).apply(item);
                if (fragment != null && !fragment.isBlank()) {
                    label.append(", ").append(fragment.strip());
                }
            }
            labels.put(item, label.toString());
        }
        return labels;
    }

    /** Quem ainda repete o rótulo ganha a posição entre os iguais: "2º da lista". */
    private static <T> Map<T, String> withPosition(Map<T, String> labels, List<T> ordered) {
        Map<String, Integer> seen = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (T item : ordered) {
            counts.merge(labels.get(item).toLowerCase(Locale.ROOT), 1L, Long::sum);
        }
        Map<T, String> result = new IdentityHashMap<>();
        for (T item : ordered) {
            String label = labels.get(item);
            String lower = label.toLowerCase(Locale.ROOT);
            if (counts.get(lower) > 1) {
                int position = seen.merge(lower, 1, Integer::sum);
                result.put(item, label + ", " + position + "º da lista");
            } else {
                result.put(item, label);
            }
        }
        return result;
    }

    /** O rótulo sem o desempate ", 2º da lista", para mostrar na tela, onde o número da linha já ordena. */
    public static String withoutPosition(String label) {
        return label.replaceFirst(", \\d+º da lista$", "");
    }

    /** O texto inteiro e cada prefixo antes de uma vírgula: o nome pode ter vírgula, o rótulo tem as suas. */
    private static List<String> basesOf(String text) {
        List<String> bases = new ArrayList<>();
        bases.add(text);
        int comma = text.indexOf(',');
        while (comma > 0) {
            bases.add(text.substring(0, comma).strip());
            comma = text.indexOf(',', comma + 1);
        }
        return bases;
    }

    private static boolean sameName(String a, String b) {
        return a != null && b != null && fold(a).equals(fold(b));
    }

    /**
     * O nome do jeito de comparar: sem espaço nas pontas, minúsculo e sem acento. A pessoa escreve "Talhao Guerra",
     * o modelo corrige para "Talhão Guerra", e os dois têm de achar o mesmo talhão.
     */
    /**
     * O nome sem as aspas que o modelo às vezes copia do botão ({@code "Talhão 1"}, {@code “Talhão 1”},
     * {@code talhão "Talhão 1"}): com elas, a busca não achava nada e os mesmos botões voltavam (laço). Só o trecho
     * entre o primeiro par de aspas fica; sem aspas, o texto volta como veio, sem os brancos das pontas.
     */
    public static String unquoted(String typed) {
        String text = typed == null ? "" : typed.strip();
        Matcher quoted = QUOTED.matcher(text);
        return quoted.matches() ? quoted.group(1).strip() : text;
    }

    private static final Pattern QUOTED = Pattern.compile("[^\"“”'‘’«»]*[\"“'‘«](.+?)[\"”'’»]\\s*");

    /** A frase com o nome, sem repetir o substantivo ("no Talhão 01"): a regra mora em {@link NamedPhrase}. */
    public static String named(String phrase, String name) {
        return NamedPhrase.of(phrase, name);
    }

    /** O que vai antes do nome; o pedido do botão ({@link Choices#ref}) usa a mesma regra da tela. */
    static String leadFor(String phrase, String name) {
        return NamedPhrase.lead(phrase, name);
    }

    public static String fold(String name) {
        if (name == null) {
            return "";
        }
        return ACCENTS.matcher(Normalizer.normalize(name.strip(), Normalizer.Form.NFD)).replaceAll("")
                .toLowerCase(Locale.ROOT);
    }

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    private static String key(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }
}
