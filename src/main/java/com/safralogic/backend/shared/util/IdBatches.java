package com.safralogic.backend.shared.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Parte uma lista de ids em lotes para o {@code IN (...)} não crescer sem limite (a lista sem página passa
 * todos os ids de uma vez). Ids repetidos entram uma vez só, na ordem em que apareceram.
 */
public final class IdBatches {

    /** Tamanho de lote que cabe com folga no limite de parâmetros do driver. */
    public static final int DEFAULT_SIZE = 1_000;

    private IdBatches() {
    }

    public static <T> List<List<T>> of(Collection<T> ids) {
        return of(ids, DEFAULT_SIZE);
    }

    public static <T> List<List<T>> of(Collection<T> ids, int size) {
        if (size < 1) {
            throw new IllegalArgumentException("O tamanho do lote precisa ser positivo");
        }
        List<T> distinct = new ArrayList<>(new LinkedHashSet<>(ids));
        List<List<T>> batches = new ArrayList<>();
        for (int from = 0; from < distinct.size(); from += size) {
            batches.add(distinct.subList(from, Math.min(from + size, distinct.size())));
        }
        return batches;
    }
}
