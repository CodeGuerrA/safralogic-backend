package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SortOrder;

/** Histórico paginado: o dono é filtro da consulta, a ordem é total e o total vem escrito na página. */
@DataJpaTest
@Import({ ReportPersistenceAdapter.class, ReportPersistenceMapperImpl.class })
class ReportPersistenceAdapterPagingTest {

    private static final List<SortOrder> NEWEST_FIRST = List.of(new SortOrder("createdAt", false, false), new SortOrder("id", false, false));

    @Autowired private ReportPersistenceAdapter adapter;
    @Autowired private ReportRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private void save(String owner, int n) {
        adapter.save(Report.builder().farmId(1L).fieldId(2L).type(ReportType.values()[0])
                .fileName("r" + n + ".pdf").objectKey("key-" + owner + "-" + n).generatedBy(owner).build());
    }

    @Test
    void listsOnlyTheOwnersReports_newestFirst_withTotal() {
        for (int i = 1; i <= 25; i++) {
            save("ana", i);
        }
        save("bruno", 99);

        PageResult<Report> first = adapter.listByOwner("ana", null, new PageQuery(0, 20, NEWEST_FIRST));
        PageResult<Report> second = adapter.listByOwner("ana", null, new PageQuery(1, 20, NEWEST_FIRST));

        assertThat(first.totalElements()).isEqualTo(25);
        assertThat(first.content()).hasSize(20);
        assertThat(second.content()).hasSize(5);
        assertThat(first.content().get(0).getFileName()).isEqualTo("r25.pdf");
        assertThat(second.content().get(4).getFileName()).isEqualTo("r1.pdf");
        assertThat(first.content()).allMatch(r -> r.getGeneratedBy().equals("ana"));
    }

    @Test
    void ownerWithoutReports_getsAnEmptyPage() {
        save("bruno", 1);

        assertThat(adapter.listByOwner("ana", null, new PageQuery(0, 20, NEWEST_FIRST)).totalElements()).isZero();
    }
}
