package com.safralogic.backend.modules.agrocalculator.domain.dto;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O texto que identifica uma opção na mensagem que o botão envia: o título, limpo. Com dois títulos iguais na mesma
 * lista (o mesmo arquivo lido duas vezes), o título sozinho não desempata, e o texto leva o detalhe, que é a hora da
 * leitura: {@code laudo.pdf, lido em 27/08/2026, 10h09}. A hora não muda quando chega laudo novo, ao contrário da
 * posição. Só quando o detalhe também se repete (lido no mesmo minuto) o texto leva a posição:
 * {@code laudo.pdf (2º da lista)}, formato que também continua valendo para os botões antigos da conversa. Quem gera o
 * texto (o botão) e quem o lê (a escolha do laudo) usam esta classe, e o formato fica num lugar só.
 */
public final class SoilChoiceToken {

    private static final Pattern PLACE = Pattern.compile("^(.*\\S)\\s*\\((\\d{1,3})º da lista\\)$");

    /** "2", "2.", "laudo 2", "camada 2", "opção 2", "nº 2": a pessoa respondeu com o número que a tela desenhou. */
    private static final Pattern NUMBER = Pattern.compile(
            "^(?:(?:laudo|camada|amostra|m[eé]todo|op[cç][aã]o|n[ºo°]?)\\s*)?(\\d{1,3})\\.?$");

    /** O título e a posição (a partir de 0) que o texto cita. */
    public record Place(String title, int index) {
    }

    private SoilChoiceToken() {
    }

    /** O texto da opção de posição {@code index} (a partir de 0): o título, com a posição só se ele se repete. */
    public static String of(List<SoilChoiceOption> options, int index) {
        SoilChoiceOption option = options.get(index);
        String title = option.title();
        List<SoilChoiceOption> sameTitle = options.stream().filter(other -> sameTitle(other.title(), title)).toList();
        if (sameTitle.size() == 1) {
            return title.strip();
        }
        String detail = option.detail();
        boolean detailTellsApart = detail != null && !detail.isBlank()
                && sameTitle.stream().filter(other -> other.detail() != null && sameTitle(other.detail(), detail))
                        .count() == 1;
        if (detailTellsApart) {
            String strippedDetail = detail.strip();
            return title.strip() + ", " + strippedDetail.substring(0, 1).toLowerCase(Locale.ROOT)
                    + strippedDetail.substring(1);
        }
        return title.strip() + " (" + (index + 1) + "º da lista)";
    }

    /**
     * Os dois textos citam o mesmo título? A mesma regra para quem gera o botão e para quem lê a escolha: sem diferença
     * de maiúscula, de espaço, de ponto final ou de aspa (o pedido do botão troca a aspa dupla pela simples).
     */
    public static boolean sameTitle(String one, String other) {
        return normalize(one).equals(normalize(other));
    }

    /** A forma comparável de um título: sem acento, sem caixa, sem espaço duplo, sem ponto final e com aspa simples. */
    public static String normalize(String text) {
        String withoutAccents = ACCENTS.matcher(Normalizer.normalize(text.strip(), Normalizer.Form.NFD)).replaceAll("");
        return withoutAccents.toLowerCase(Locale.ROOT).replace('"', '\'').replaceAll("\\s+", " ").replaceAll("[.]$", "");
    }

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    /** A posição digitada, a partir de 1; vazio para o que não é só um número. */
    public static OptionalInt parseNumber(String typed) {
        if (typed == null) {
            return OptionalInt.empty();
        }
        Matcher matcher = NUMBER.matcher(typed.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "));
        return matcher.matches() ? OptionalInt.of(Integer.parseInt(matcher.group(1))) : OptionalInt.empty();
    }

    /** O título e a posição citados, quando o texto tem a forma {@code título (2º da lista)}. */
    public static Optional<Place> parsePlace(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher matcher = PLACE.matcher(text.strip());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new Place(matcher.group(1), Integer.parseInt(matcher.group(2)) - 1));
    }
}
