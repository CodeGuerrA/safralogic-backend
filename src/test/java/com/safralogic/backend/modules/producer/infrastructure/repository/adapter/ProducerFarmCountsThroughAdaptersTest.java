package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmCountsByProducerAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

/**
 * A contagem de fazendas chega nos leitores do produtor pela porta do módulo de fazendas (sem subselect na
 * tabela alheia): lista paginada, busca por id, por nome, detalhes, e a escrita que devolve o produtor.
 */
@DataJpaTest
@Import({ ProducerQueryAdapter.class, ProducerPersistenceAdapter.class, ProducerPersistenceMapperImpl.class,
        ProducerMapperDetailsImpl.class, ProducerFarmCountEnricher.class, FarmCountsByProducerAdapter.class,
        IfMatchPrecondition.class })
class ProducerFarmCountsThroughAdaptersTest {

    @Autowired private ProducerQueryAdapter query;
    @Autowired private ProducerPersistenceAdapter persistence;
    @Autowired private TestEntityManager em;

    private Long withFarmsId;

    @BeforeEach
    void setup() {
        withFarmsId = producer("Com fazendas", "a");
        Long withoutFarmsId = producer("Sem fazendas", "b");
        assertThat(withoutFarmsId).isNotNull();
        farm(withFarmsId, "F1", true);
        farm(withFarmsId, "F2", true);
        farm(withFarmsId, "F3", false);
        em.flush();
        em.clear();
    }

    private Long producer(String name, String tag) {
        return em.persistAndFlush(ProducerJpaEntity.builder().name(name).email(tag + "@teste.com").whatsapp("6199999000" + tag.length()).document("doc-" + tag)
                .documentType(DocumentType.CPF).userId("ana").active(true).build()).getId();
    }

    private void farm(Long producerId, String name, boolean active) {
        em.persist(FarmJpaEntity.builder().name(name).city("C").state("ST").producerId(producerId).userId("ana")
                .active(active).build());
    }

    @Test
    void pagedList_countsActiveFarms_andZeroWhenTheProducerHasNone() {
        var page = query.findAll("ana", new PageQuery(0, 20, List.of()));

        assertThat(page.content()).extracting(Producer::getName, Producer::getFarmCount)
                .containsExactlyInAnyOrder(tuple("Com fazendas", 2), tuple("Sem fazendas", 0));
    }

    @Test
    void findByIdWithFarmCount_andFindByName_carryTheCount() {
        assertThat(query.findByIdWithFarmCount(withFarmsId, "ana")).get().extracting(Producer::getFarmCount)
                .isEqualTo(2);
        assertThat(query.findByName("ana", "Sem fazendas")).extracting(Producer::getFarmCount).containsExactly(0);
    }

    @Test
    void findById_andFindByUserId_doNotCount_becauseNothingGoesOutInTheResponse() {
        assertThat(query.findById(withFarmsId, "ana")).get().extracting(Producer::getFarmCount).isNull();
        assertThat(query.findByUserId("ana")).extracting(Producer::getFarmCount).containsOnlyNulls();
    }

    @Test
    void details_mapEveryField_andCountByProducer() {
        assertThat(query.findAllDetailsByUserId("ana")).containsExactlyInAnyOrder(
                new ProducerResponseDetails("Com fazendas", "a@teste.com", "61999990001", "***.***.***-**",
                        DocumentType.CPF, true, 2),
                new ProducerResponseDetails("Sem fazendas", "b@teste.com", "61999990001", "***.***.***-**",
                        DocumentType.CPF, true, 0));
    }

    @Test
    void update_returnsTheProducerWithItsCount_andBatchSaveAndANewProducerStayWithoutOne() {
        Producer existing = query.findById(withFarmsId, "ana").orElseThrow();

        assertThat(persistence.update(existing).getFarmCount()).isEqualTo(2);
        assertThat(persistence.saveAll(List.of(existing))).extracting(Producer::getFarmCount).containsOnlyNulls();

        Producer created = persistence.save(Producer.builder().name("Novo").email("novo@teste.com")
                .document("doc-novo").documentType(DocumentType.CPF).userId("ana").active(true).build());
        assertThat(created.getId()).isNotNull();
        assertThat(created.getFarmCount()).isNull();
    }
}
