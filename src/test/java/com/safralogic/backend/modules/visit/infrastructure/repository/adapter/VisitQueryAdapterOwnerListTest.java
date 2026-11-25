package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SortOrder;

/**
 * Lista geral de visitas do dono (para o app): escopo pelo dono da fazenda, filtros opcionais por
 * talhão e período, ordem total e consultas em número constante (sem N+1).
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import({ CrossModulePortsTestConfig.class, VisitQueryAdapter.class, VisitPersistenceMapperImpl.class,
        VisitDiagnosticItemPersistenceMapperImpl.class, AgriculturalLibraryPersistenceMapperImpl.class })
class VisitQueryAdapterOwnerListTest {

    private static final List<SortOrder> NEWEST_FIRST = List.of(new SortOrder("date", false, false), new SortOrder("startTime", false, false),
            new SortOrder("id", false, false));

    @Autowired private VisitQueryAdapter adapter;
    @Autowired private VisitRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private EntityManager entityManager;

    private FieldJpaEntity anaField1;
    private FieldJpaEntity anaField2;
    private FieldJpaEntity brunoField;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        anaField1 = field("ana", "A1");
        anaField2 = field("ana", "A2");
        brunoField = field("bruno", "B1");
    }

    private FieldJpaEntity field(String userId, String identification) {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId(userId);
        producer.setEmail(userId + identification + "@teste.com");
        producer.setDocument("doc-" + userId + "-" + identification); // documento é único
        producer = em.persistAndFlush(producer);
        FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name("Fazenda " + userId).city("C")
                .state("ST").producerId(producer.getId()).userId(userId).active(true).build());
        return em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification(identification)
                .area(BigDecimal.TEN).soilType("S").active(true).build());
    }

    private void visit(FieldJpaEntity field, LocalDate date) {
        repository.saveAndFlush(VisitJpaEntity.builder().fieldId(field.getId()).cycleId(1L).title("V " + date)
                .date(date).startTime(LocalTime.NOON).userId(em.find(FarmJpaEntity.class, field.getFarmId()).getUserId())
                .status(VisitStatus.OPEN).build());
    }

    private PageQuery page(int number, int size) {
        return new PageQuery(number, size, NEWEST_FIRST);
    }

    @Test
    void listsOnlyVisitsOfFieldsOwnedByTheUser_newestFirst() {
        visit(anaField1, LocalDate.of(2026, 3, 1));
        visit(anaField2, LocalDate.of(2026, 3, 3));
        visit(brunoField, LocalDate.of(2026, 3, 2));

        PageResult<Visit> result = adapter.findAllByOwner("ana", null, null, null, page(0, 20));

        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.content()).extracting(Visit::getDate)
                .containsExactly(LocalDate.of(2026, 3, 3), LocalDate.of(2026, 3, 1));
    }

    @Test
    void filtersByFieldAndByPeriod_bothEndsInclusive() {
        visit(anaField1, LocalDate.of(2026, 3, 1));
        visit(anaField1, LocalDate.of(2026, 3, 10));
        visit(anaField1, LocalDate.of(2026, 3, 20));
        visit(anaField2, LocalDate.of(2026, 3, 10));

        PageResult<Visit> byField = adapter.findAllByOwner("ana", anaField2.getId(), null, null, page(0, 20));
        PageResult<Visit> byPeriod = adapter.findAllByOwner("ana", anaField1.getId(),
                LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 20), page(0, 20));
        PageResult<Visit> onlyFrom = adapter.findAllByOwner("ana", null, LocalDate.of(2026, 3, 11), null, page(0, 20));
        PageResult<Visit> onlyTo = adapter.findAllByOwner("ana", null, null, LocalDate.of(2026, 3, 1), page(0, 20));

        assertThat(byField.totalElements()).isEqualTo(1);
        assertThat(byPeriod.totalElements()).isEqualTo(2);
        assertThat(onlyFrom.totalElements()).isEqualTo(1);
        assertThat(onlyTo.totalElements()).isEqualTo(1);
    }

    @Test
    void anotherUsersFieldFilter_returnsNothing() {
        visit(brunoField, LocalDate.of(2026, 3, 1));

        assertThat(adapter.findAllByOwner("ana", brunoField.getId(), null, null, page(0, 20)).totalElements())
                .isZero();
    }

    @Test
    void pagesWithTotal_andDoesNotRunOneQueryPerVisit() {
        for (int day = 1; day <= 25; day++) {
            visit(anaField1, LocalDate.of(2026, 3, day));
        }
        em.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        PageResult<Visit> first = adapter.findAllByOwner("ana", null, null, null, page(0, 20));

        assertThat(first.totalElements()).isEqualTo(25);
        assertThat(first.content()).hasSize(20);
        // fazendas do dono + talhões do dono (o dono vem dos outros módulos, pelas portas) + página + contagem +
        // itens diagnósticos em lote: constante, não 20 + 4.
        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(5);
    }
}
