package com.safralogic.backend.shared.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class PageResultTest {

    @Test
    void constructor_mutableContentList_isCopiedSoLaterChangesDoNotLeakIn() {
        List<Integer> content = new ArrayList<>(List.of(1, 2));

        PageResult<Integer> page = new PageResult<>(content, 42);
        content.add(3);

        assertThat(page.content()).containsExactly(1, 2);
        assertThat(page.totalElements()).isEqualTo(42);
    }

    @Test
    void constructor_negativeTotal_isRejected() {
        assertThatThrownBy(() -> new PageResult<>(List.of(), -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
