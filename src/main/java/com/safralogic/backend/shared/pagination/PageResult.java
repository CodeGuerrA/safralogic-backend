package com.safralogic.backend.shared.pagination;

import java.util.List;
import java.util.function.Function;

/**
 * Uma página de resultados: o conteúdo e o total de registros da consulta inteira. Tipo puro, sem Spring Data.
 */
public record PageResult<T>(List<T> content, long totalElements) {

    public PageResult {
        content = List.copyOf(content);
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must not be negative");
        }
    }

    public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
        return new PageResult<>(content.stream().<R>map(mapper).toList(), totalElements);
    }
}
