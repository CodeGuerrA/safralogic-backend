package com.safralogic.backend.shared.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class PageQueryTest {

    @Test
    void constructor_negativePage_isRejected() {
        assertThatThrownBy(() -> PageQuery.of(-1, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_sizeZero_isRejected() {
        assertThatThrownBy(() -> PageQuery.of(0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_nullSort_becomesEmptyList() {
        assertThat(new PageQuery(0, 10, null).sort()).isEmpty();
    }

    @Test
    void constructor_mutableSortList_isCopiedSoLaterChangesDoNotLeakIn() {
        List<SortOrder> sort = new ArrayList<>(List.of(SortOrder.asc("name")));

        PageQuery query = new PageQuery(0, 10, sort);
        sort.add(SortOrder.desc("date"));

        assertThat(query.sort()).containsExactly(SortOrder.asc("name"));
        assertThatThrownBy(() -> query.sort().add(SortOrder.asc("id"))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void isUnpaged_regularQuery_isFalse() {
        assertThat(PageQuery.of(0, 20).isUnpaged()).isFalse();
    }

    @Test
    void isUnpaged_unpagedQuery_isTrueAndKeepsSort() {
        PageQuery query = PageQuery.unpaged(List.of(SortOrder.desc("date")));

        assertThat(query.isUnpaged()).isTrue();
        assertThat(query.page()).isZero();
        assertThat(query.sort()).containsExactly(SortOrder.desc("date"));
    }

    @Test
    void sortOrder_blankProperty_isRejected() {
        assertThatThrownBy(() -> SortOrder.asc(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
