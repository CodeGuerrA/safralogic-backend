package com.safralogic.backend.shared.pagination;

import java.util.List;

/**
 * Pedido de uma página, no vocabulário do domínio: qual página, de que tamanho e em que ordem.
 * Tipo puro, sem Spring Data; {@link SpringPages} converte de e para o {@code Pageable}.
 * {@link #unpaged(List)} representa "tudo, sem recorte" (o {@code Pageable.unpaged()} do Spring).
 */
public record PageQuery(int page, int size, List<SortOrder> sort) {

    private static final int UNPAGED_SIZE = Integer.MAX_VALUE;

    public PageQuery {
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        sort = sort == null ? List.of() : List.copyOf(sort);
    }

    public static PageQuery of(int page, int size) {
        return new PageQuery(page, size, List.of());
    }

    public static PageQuery unpaged(List<SortOrder> sort) {
        return new PageQuery(0, UNPAGED_SIZE, sort);
    }

    public boolean isUnpaged() {
        return size == UNPAGED_SIZE;
    }
}
