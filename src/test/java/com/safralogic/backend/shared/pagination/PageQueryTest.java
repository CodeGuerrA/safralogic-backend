package com.safralogic.backend.shared.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class PageQueryTest {

    @Test
    void constructor_negativePage_isRejected() {
        assertThatThrownBy(() -> new PageQuery(-1, 10, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_sizeZero_isRejected() {
        assertThatThrownBy(() -> new PageQuery(0, 0, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_nullSort_becomesEmptyList() {
        assertThat(new PageQuery(0, 10, null).sort()).isEmpty();
    }

    @Test
    void constructor_mutableSortList_isCopiedSoLaterChangesDoNotLeakIn() {
        List<SortOrder> sort = new ArrayList<>(List.of(new SortOrder("name", true, false)));

        PageQuery query = new PageQuery(0, 10, sort);
        sort.add(new SortOrder("date", false, false));

        assertThat(query.sort()).containsExactly(new SortOrder("name", true, false));
        assertThatThrownBy(() -> query.sort().add(new SortOrder("id", true, false))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void isUnpaged_regularQuery_isFalse() {
        assertThat(new PageQuery(0, 20, List.of()).isUnpaged()).isFalse();
    }

    @Test
    void isUnpaged_unpagedQuery_isTrueAndKeepsSort() {
        PageQuery query = PageQuery.unpaged(List.of(new SortOrder("date", false, false)));

        assertThat(query.isUnpaged()).isTrue();
        assertThat(query.page()).isZero();
        assertThat(query.sort()).containsExactly(new SortOrder("date", false, false));
    }

    @Test
    void sortOrder_blankProperty_isRejected() {
        assertThatThrownBy(() -> new SortOrder(" ", true, false)).isInstanceOf(IllegalArgumentException.class);
    }
}
