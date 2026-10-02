package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;

/**
 * Uma tabela de interpretação transcrita do manual: faixas em ordem crescente, cada uma com o
 * teto e se ele entra na faixa, e a última aberta. O manual escreve "< 1,5" ou "≤ 15"; o
 * valor que cai no vão entre faixas de inteiros ("0-3" e "4-7") vai para a de cima, a mesma
 * regra do teto usada na classe de m% dos índices.
 */
public record InterpretationTable(String source, InterpretationUnit unit, List<Band> bands) {

    /** Uma faixa; ceiling nulo só na última. */
    public record Band(String label, BigDecimal ceiling, boolean ceilingIncluded) {
    }

    public InterpretationTable {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(unit, "unit");
        bands = List.copyOf(bands);
        if (bands.size() < 2 || bands.get(bands.size() - 1).ceiling() != null
                || bands.subList(0, bands.size() - 1).stream().anyMatch(band -> band.ceiling() == null)) {
            throw new IllegalArgumentException("Tabela " + source + ": só a última faixa fica aberta");
        }
    }

    public static InterpretationTable of(String source, InterpretationUnit unit, Band... bands) {
        return new InterpretationTable(source, unit, List.of(bands));
    }

    /** "≤ teto" (ou a faixa "a até b" do manual). */
    public static Band upTo(String label, String ceiling) {
        return new Band(label, new BigDecimal(ceiling), true);
    }

    /** "< teto". */
    public static Band below(String label, String ceiling) {
        return new Band(label, new BigDecimal(ceiling), false);
    }

    /** A última faixa, acima do teto da anterior. */
    public static Band above(String label) {
        return new Band(label, null, false);
    }

    /** Índice da faixa do valor, a partir de 0. */
    public int classify(BigDecimal value) {
        for (int index = 0; index < bands.size() - 1; index++) {
            Band band = bands.get(index);
            int comparison = value.compareTo(band.ceiling());
            if (comparison < 0 || (comparison == 0 && band.ceilingIncluded())) {
                return index;
            }
        }
        return bands.size() - 1;
    }

    public List<String> scale() {
        return bands.stream().map(Band::label).toList();
    }
}
