package com.safralogic.backend.shared.pagination;

import java.util.Objects;

/**
 * Uma ordenação pedida a uma consulta paginada: a propriedade, o sentido e se a comparação ignora maiúsculas.
 * Tipo puro do domínio, sem Spring Data; a conversão para o {@code Sort} do Spring fica em {@link SpringPages}.
 */
public record SortOrder(String property, boolean ascending, boolean ignoreCase) {

    public SortOrder {
        Objects.requireNonNull(property, "property");
        if (property.isBlank()) {
            throw new IllegalArgumentException("property must not be blank");
        }
    }
}
