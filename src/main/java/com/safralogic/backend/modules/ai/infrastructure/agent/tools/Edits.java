package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Um campo que o assistente propõe mudar: o que a pessoa pediu e como lê o valor atual no registro. Só o que
 * realmente muda entra na proposta, no cartão de confirmação e no desfazer.
 */
public final class Edits {

    private Edits() {
    }

    /**
     * @param key      nome interno do campo, para o gravador saber qual valor trocar
     * @param label    como o cartão chama o campo
     * @param read     lê o valor atual no registro
     * @param proposed o valor pedido, já normalizado; nulo quando a pessoa não pediu mudança
     * @param ignoreCase só o e-mail ignora maiúsculas (o sistema o grava em minúsculas); nos demais textos
     *                   "Boa Vista" e "boa vista" são valores diferentes
     */
    public record Field<S>(String key, String label, Function<S, Object> read, Object proposed,
            boolean ignoreCase) {

        /** O valor pedido existe e difere do atual. */
        public boolean changes(S current) {
            return proposed != null && !matches(read.apply(current), proposed);
        }

        /** Os dois valores são o mesmo para este campo. */
        public boolean matches(Object a, Object b) {
            if (ignoreCase && a instanceof String x && b instanceof String y) {
                return x.strip().equalsIgnoreCase(y.strip());
            }
            return same(a, b);
        }
    }

    public static <S> Field<S> text(String key, String label, Function<S, String> read, String proposed) {
        return new Field<>(key, label, read::apply, proposed == null || proposed.isBlank() ? null : proposed.strip(),
                false);
    }

    /** O e-mail: maiúsculas não contam, porque o sistema grava em minúsculas. */
    public static <S> Field<S> email(String key, String label, Function<S, String> read, String proposed) {
        Field<S> field = text(key, label, read, proposed);
        return new Field<>(key, label, field.read(), field.proposed(), true);
    }

    /** Campo de qualquer tipo comparável por {@code equals} (data, hora, enum). */
    public static <S> Field<S> value(String key, String label, Function<S, Object> read, Object proposed) {
        return new Field<>(key, label, read, proposed, false);
    }

    public static <S> Field<S> number(String key, String label, Function<S, BigDecimal> read, BigDecimal proposed) {
        return new Field<>(key, label, read::apply, proposed, false);
    }

    /** Os campos que mudam, em relação ao registro atual. */
    public static <S> List<Field<S>> changed(S current, List<Field<S>> fields) {
        return fields.stream().filter(field -> field.changes(current)).toList();
    }

    /** As linhas "rótulo: antes → depois" do cartão, só dos campos que mudam. */
    public static <S> List<String> lines(S current, List<Field<S>> fields) {
        List<String> lines = new ArrayList<>();
        for (Field<S> field : changed(current, fields)) {
            lines.add(field.label() + ": " + display(field.read().apply(current)) + " → " + display(field.proposed()));
        }
        return lines;
    }

    /**
     * Igualdade para decidir "mudou ou não": número pela grandeza (10 e 10.0 são o mesmo) e texto sem os
     * espaços das pontas, diferenciando maiúsculas (só o e-mail ignora, em {@link Field#matches}).
     */
    public static boolean same(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        if (a instanceof String x && b instanceof String y) {
            return x.strip().equals(y.strip());
        }
        return Objects.equals(a, b);
    }

    private static String display(Object value) {
        if (value == null || (value instanceof String s && s.isBlank())) {
            return "(vazio)";
        }
        return value instanceof BigDecimal number ? decimal(number) : value.toString();
    }

    /**
     * O número como o cartão de confirmação mostra: vírgula decimal, ponto de milhar e sem zeros sobrando
     * ("120,5", "1.234,5"). Fonte única do formato dos números que o assistente propõe gravar.
     */
    public static String decimal(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        // DecimalFormat não é thread-safe: um por chamada.
        DecimalFormat format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.of("pt", "BR")));
        format.setMaximumFractionDigits(Math.max(0, stripped.scale()));
        return format.format(stripped);
    }
}
