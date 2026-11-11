package com.safralogic.backend.shared.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class PageResultTest {

    @Test
    void map_content_isTransformedInOrderAndTotalIsKept() {
        PageResult<Integer> page = new PageResult<>(List.of(1, 2, 3), 42);

        PageResult<String> mapped = page.map(n -> "n" + n);

        assertThat(mapped.content()).containsExactly("n1", "n2", "n3");
        assertThat(mapped.totalElements()).isEqualTo(42);
    }

    @Test
    void map_emptyPage_staysEmptyWithSameTotal() {
        PageResult<String> mapped = new PageResult<Integer>(List.of(), 7).map(String::valueOf);

        assertThat(mapped.content()).isEmpty();
        assertThat(mapped.totalElements()).isEqualTo(7);
    }

    @Test
    void constructor_negativeTotal_isRejected() {
        assertThatThrownBy(() -> new PageResult<>(List.of(), -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
