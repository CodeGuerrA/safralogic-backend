package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.reports.domain.dto.ReportSearchCriteria;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.SortOrder;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Busca no histórico, só na tabela de relatórios: casa com o nome do arquivo (sem diferenciar maiúsculas nem
 * acentos) ou com os ids de talhão e de safra que os módulos donos entregaram, e nunca sai do conjunto do dono
 * (a busca só acrescenta condição, não troca o filtro). Quem acha o id pelo nome é testado nos módulos donos.
 */
@DataJpaTest
@Import({ ReportPersistenceAdapter.class, ReportPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReportPersistenceAdapterSearchTest {

    private static final PageQuery NEWEST_FIRST = new PageQuery(0, 20,
            List.of(new SortOrder("createdAt", false, false), new SortOrder("id", false, false)));
    private static final long CYCLE_ID = 5000L;

    @Autowired private ReportPersistenceAdapter adapter;
    @Autowired private ReportRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;
    private Hierarchy bruno;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
    }

    private Long save(String owner, Hierarchy h, Long cycleId, String fileName) {
        return adapter.save(Report.builder().farmId(h.farmId()).fieldId(h.fieldId()).cycleId(cycleId)
                .type(ReportType.values()[0]).fileName(fileName).objectKey("key-" + owner + "-" + fileName)
                .generatedBy(owner).build()).getId();
    }

    private List<Long> search(String owner, String term, List<Long> fieldIds, List<Long> cycleIds) {
        return adapter.listByOwner(owner, new ReportSearchCriteria(term, fieldIds, cycleIds), NEWEST_FIRST).content()
                .stream().map(Report::getId).toList();
    }

    private List<Long> search(String owner, String term) {
        return search(owner, term, List.of(), List.of());
    }

    @Test
    void search_fileNameTerm_ignoraCaixaEAcento() {
        Long visit = save("ana", ana, null, "Relatório-Visita-20261116.pdf");
        save("ana", ana, null, "relatorio-field-20261116.pdf");

        assertThat(search("ana", "visita")).containsExactly(visit);
        assertThat(search("ana", "RELATORIO-VISITA")).containsExactly(visit);
        assertThat(search("ana", "relatório-visita")).containsExactly(visit);
    }

    @Test
    void search_fieldIdsFromTheOwnerModule_casaPeloIdDoTalhao() {
        Long reportId = save("ana", ana, null, "relatorio-a.pdf");

        assertThat(search("ana", "acai", List.of(ana.fieldId()), List.of())).containsExactly(reportId);
        assertThat(search("ana", "acai")).isEmpty();
    }

    @Test
    void search_cycleIdsFromTheOwnerModule_casaPeloIdDaSafra() {
        Long withCycle = save("ana", ana, CYCLE_ID, "relatorio-a.pdf");
        save("ana", ana, null, "relatorio-b.pdf");

        assertThat(search("ana", "safra", List.of(), List.of(CYCLE_ID))).containsExactly(withCycle);
    }

    @Test
    void search_emptyIdLists_filtraSoPeloArquivoSemErroDeSql() {
        Long reportId = save("ana", ana, null, "relatorio-a.pdf");

        assertThat(search("ana", "relatorio-a", List.of(), List.of())).containsExactly(reportId);
        assertThat(adapter.listByOwner("ana", new ReportSearchCriteria("relatorio-a", null, null), NEWEST_FIRST)
                .content()).hasSize(1);
    }

    @Test
    void search_idsOfAnotherOwner_neverReturnAReportThatIsNotTheOwners() {
        Long mine = save("ana", ana, null, "relatorio-a.pdf");
        save("bruno", bruno, CYCLE_ID, "relatorio-b.pdf");

        assertThat(search("ana", "x", List.of(ana.fieldId(), bruno.fieldId()), List.of(CYCLE_ID)))
                .containsExactly(mine);
        assertThat(search("ana", null)).containsExactly(mine);
    }

    @Test
    void search_nullOrBlankTerm_retornaTudoDoDonoMaisRecentePrimeiro() {
        Long first = save("ana", ana, null, "relatorio-a.pdf");
        Long second = save("ana", ana, null, "relatorio-b.pdf");
        save("bruno", bruno, null, "relatorio-c.pdf");

        assertThat(search("ana", null)).containsExactly(second, first);
        assertThat(search("ana", "")).containsExactly(second, first);
        assertThat(search("ana", "   ")).containsExactly(second, first);
        assertThat(adapter.listByOwner("ana", null, NEWEST_FIRST).totalElements()).isEqualTo(2);
    }

    @Test
    void search_likeWildcardsInTheTerm_tratadosComoLetraLiteral() {
        save("ana", ana, null, "relatorio-a.pdf");

        assertThat(search("ana", "%")).isEmpty();
        assertThat(search("ana", "_")).isEmpty();
        assertThat(search("ana", "a%a")).isEmpty();
        assertThat(search("ana", "' OR 1=1 --")).isEmpty();
    }

    @Test
    void search_totalElements_refleteOFiltro() {
        for (int i = 0; i < 3; i++) {
            save("ana", ana, null, "relatorio-" + i + ".pdf");
        }

        assertThat(adapter.listByOwner("ana", new ReportSearchCriteria("relatorio", List.of(), List.of()),
                new PageQuery(0, 2, NEWEST_FIRST.sort())).totalElements()).isEqualTo(3);
        assertThat(search("ana", "nada")).isEmpty();
    }
}
