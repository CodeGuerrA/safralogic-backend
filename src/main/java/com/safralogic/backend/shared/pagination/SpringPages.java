package com.safralogic.backend.shared.pagination;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Ponte entre o tipo de página do domínio ({@link PageQuery}, {@link PageResult}) e a paginação do Spring Data.
 * Usada pela aplicação (que recebe {@code Pageable} e devolve {@code Page}) e pelos adaptadores de persistência
 * (que falam com os repositórios do Spring Data). O domínio nunca a importa.
 */
public final class SpringPages {

    private SpringPages() {
    }

    public static PageQuery toQuery(Pageable pageable) {
        List<SortOrder> sort = pageable.getSort().stream()
                .map(order -> new SortOrder(order.getProperty(), order.isAscending(), order.isIgnoreCase()))
                .toList();
        if (pageable.isUnpaged()) {
            return PageQuery.unpaged(sort);
        }
        return new PageQuery(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    public static Pageable toPageable(PageQuery query) {
        Sort sort = Sort.by(query.sort().stream().map(SpringPages::toOrder).toList());
        if (query.isUnpaged()) {
            return Pageable.unpaged(sort);
        }
        return PageRequest.of(query.page(), query.size(), sort);
    }

    public static <T> PageResult<T> toResult(Page<T> page) {
        return new PageResult<>(page.getContent(), page.getTotalElements());
    }

    public static <T> Page<T> toPage(PageResult<T> result, Pageable pageable) {
        return new PageImpl<>(result.content(), pageable, result.totalElements());
    }

    private static Sort.Order toOrder(SortOrder order) {
        Sort.Order spring = order.ascending() ? Sort.Order.asc(order.property()) : Sort.Order.desc(order.property());
        return order.ignoreCase() ? spring.ignoreCase() : spring;
    }
}
