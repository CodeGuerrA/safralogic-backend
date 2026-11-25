package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldCountsByFarmAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

/**
 * A contagem de talhões chega nos leitores da fazenda pela porta do módulo de talhões (sem subselect na
 * tabela alheia): lista paginada, busca por id, por nome, detalhes, e a escrita que devolve a fazenda.
 */
@DataJpaTest
@Import({ FarmQueryAdapter.class, FarmPersistenceAdapter.class, FarmPersistenceMapperImpl.class, FarmDetailsMapperImpl.class,
        FarmFieldCountEnricher.class, FieldCountsByFarmAdapter.class, IfMatchPrecondition.class })
class FarmFieldCountsThroughAdaptersTest {

    @Autowired private FarmQueryAdapter query;
    @Autowired private FarmPersistenceAdapter persistence;
    @Autowired private TestEntityManager em;

    private Long withFieldsId;
    private Long withoutFieldsId;

    @BeforeEach
    void setup() {
        withFieldsId = farm("Com talhoes");
        withoutFieldsId = farm("Sem talhoes");
        field(withFieldsId, "T1", true);
        field(withFieldsId, "T2", true);
        field(withFieldsId, "T3", false);
        em.flush();
        em.clear();
    }

    private Long farm(String name) {
        return em.persistAndFlush(FarmJpaEntity.builder().name(name).city("C").state("ST").producerId(1L).userId("ana")
                .active(true).build()).getId();
    }

    private void field(Long farmId, String identification, boolean active) {
        em.persist(FieldJpaEntity.builder().farmId(farmId).identification(identification).area(BigDecimal.TEN)
                .soilType("S").active(active).build());
    }

    @Test
    void pagedList_countsActiveFields_andZeroWhenTheFarmHasNone() {
        var page = query.listAll(null, "ana", new PageQuery(0, 20, List.of()));

        assertThat(page.content()).extracting(Farm::getName, Farm::getFieldCount)
                .containsExactlyInAnyOrder(tuple("Com talhoes", 2),
                        tuple("Sem talhoes", 0));
    }

    @Test
    void findByIdWithFieldCount_andFindByName_carryTheCount() {
        assertThat(query.findByIdWithFieldCount(withFieldsId, "ana")).get().extracting(Farm::getFieldCount)
                .isEqualTo(2);
        assertThat(query.findByName("Sem", "ana")).extracting(Farm::getFieldCount).containsExactly(0);
    }

    @Test
    void findById_andFindByProducerId_doNotCount_becauseNothingGoesOutInTheResponse() {
        assertThat(query.findById(withFieldsId, "ana")).get().extracting(Farm::getFieldCount).isNull();
        assertThat(query.findByProducerId(1L, "ana")).extracting(Farm::getFieldCount).containsOnlyNulls();
    }

    @Test
    void details_mapEveryField_andCountByFarm() {
        assertThat(query.findByUserId("ana")).containsExactlyInAnyOrder(
                new FarmResponseDetails("Com talhoes", "C", "ST", "ana", 2),
                new FarmResponseDetails("Sem talhoes", "C", "ST", "ana", 0));
    }

    @Test
    void update_returnsTheFarmWithItsCount_andBatchSaveAndANewFarmStayWithoutOne() {
        Farm existing = query.findById(withFieldsId, "ana").orElseThrow();

        assertThat(persistence.update(existing).getFieldCount()).isEqualTo(2);

        assertThat(persistence.saveAll(List.of(existing))).extracting(Farm::getFieldCount).containsOnlyNulls();

        Farm created = persistence.save(Farm.builder().name("Nova").city("C").state("ST").producerId(1L).userId("ana")
                .active(true).build());
        assertThat(created.getId()).isNotNull();
        assertThat(created.getFieldCount()).isNull();
    }
}
