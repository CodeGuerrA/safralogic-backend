package com.safralogic.backend.shared.pagination;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class SpringPagesTest {

    @Test
    void toPageable_queryWithDescendingSort_keepsPropertyAndDirection() {
        PageQuery query = new PageQuery(2, 15, List.of(new SortOrder("date", false, false), new SortOrder("id", true, false)));

        Pageable pageable = SpringPages.toPageable(query);

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(15);
        assertThat(pageable.getSort().toList()).containsExactly(Sort.Order.desc("date"), Sort.Order.asc("id"));
    }

    @Test
    void toPageable_queryWithoutSort_isUnsorted() {
        assertThat(SpringPages.toPageable(new PageQuery(0, 10, List.of())).getSort().isUnsorted()).isTrue();
    }

    @Test
    void toQuery_pageableWithIgnoreCaseOrder_keepsTheFlag() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.asc("name").ignoreCase()));

        PageQuery query = SpringPages.toQuery(pageable);

        assertThat(query.sort()).containsExactly(new SortOrder("name", true, true));
    }

    @Test
    void toQuery_thenToPageable_returnsTheSamePageable() {
        Pageable original = PageRequest.of(3, 25, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));

        assertThat(SpringPages.toPageable(SpringPages.toQuery(original))).isEqualTo(original);
    }

    @Test
    void toQuery_unpagedWithSort_roundTripsAsUnpagedKeepingSort() {
        Pageable unpaged = Pageable.unpaged(Sort.by(Sort.Order.desc("date")));

        PageQuery query = SpringPages.toQuery(unpaged);
        Pageable back = SpringPages.toPageable(query);

        assertThat(query.isUnpaged()).isTrue();
        assertThat(back.isUnpaged()).isTrue();
        assertThat(back.getSort()).isEqualTo(unpaged.getSort());
    }

    @Test
    void toResult_page_keepsContentAndTotalOfTheWholeQuery() {
        Page<String> page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 11);

        PageResult<String> result = SpringPages.toResult(page);

        assertThat(result.content()).containsExactly("a", "b");
        assertThat(result.totalElements()).isEqualTo(11);
    }

    @Test
    void toPage_result_carriesTotalAndPageMetadataOfTheRequestedPageable() {
        PageResult<String> result = new PageResult<>(List.of("a", "b"), 11);

        Page<String> page = SpringPages.toPage(result, PageRequest.of(1, 2));

        assertThat(page.getContent()).containsExactly("a", "b");
        assertThat(page.getTotalElements()).isEqualTo(11);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getTotalPages()).isEqualTo(6);
    }

    @Test
    void toPage_unpagedPageable_totalIsTheContentSize() {
        Page<String> page = SpringPages.toPage(new PageResult<>(List.of("a", "b", "c"), 3), Pageable.unpaged());

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(1);
    }
}
