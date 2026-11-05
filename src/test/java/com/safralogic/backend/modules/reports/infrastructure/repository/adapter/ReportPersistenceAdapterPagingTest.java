package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapperImpl;

/** Histórico paginado: o dono é filtro da consulta, a ordem é total e o total vem escrito na página. */
@DataJpaTest
@Import({ ReportPersistenceAdapter.class, ReportPersistenceMapperImpl.class })
class ReportPersistenceAdapterPagingTest {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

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

        Page<Report> first = adapter.listByOwner("ana", PageRequest.of(0, 20, NEWEST_FIRST));
        Page<Report> second = adapter.listByOwner("ana", PageRequest.of(1, 20, NEWEST_FIRST));

        assertThat(first.getTotalElements()).isEqualTo(25);
        assertThat(first.getContent()).hasSize(20);
        assertThat(second.getContent()).hasSize(5);
        assertThat(first.getContent().get(0).getFileName()).isEqualTo("r25.pdf");
        assertThat(second.getContent().get(4).getFileName()).isEqualTo("r1.pdf");
        assertThat(first.getContent()).allMatch(r -> r.getGeneratedBy().equals("ana"));
    }

    @Test
    void ownerWithoutReports_getsAnEmptyPage() {
        save("bruno", 1);

        assertThat(adapter.listByOwner("ana", PageRequest.of(0, 20, NEWEST_FIRST)).getTotalElements()).isZero();
    }
}
