package com.safralogic.backend.modules.visit.api.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** {@code ?sort=horaInicio,desc} continua valendo depois do renome do campo Java para {@code startTime}. */
class VisitControllerSortNamesTest {

    @Test
    void contractNamesBecomeFieldNames_keepingDirectionAndPage() {
        Pageable asked = PageRequest.of(2, 15, Sort.by(Sort.Order.desc("horaInicio"), Sort.Order.asc("date")));

        Pageable result = VisitController.sortByFieldNames(asked);

        assertThat(result.getSort()).containsExactly(Sort.Order.desc("startTime"), Sort.Order.asc("date"));
        assertThat(result.getPageNumber()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(15);
    }

    @Test
    void unknownNamesAndUnsortedRequestsPassUntouched() {
        Pageable unsorted = PageRequest.of(0, 20);
        Pageable unknown = PageRequest.of(0, 20, Sort.by("naoExiste"));

        assertThat(VisitController.sortByFieldNames(unsorted)).isSameAs(unsorted);
        assertThat(VisitController.sortByFieldNames(unknown).getSort()).containsExactly(Sort.Order.asc("naoExiste"));
        assertThat(VisitController.sortByFieldNames(Pageable.unpaged())).isEqualTo(Pageable.unpaged());
    }
}
