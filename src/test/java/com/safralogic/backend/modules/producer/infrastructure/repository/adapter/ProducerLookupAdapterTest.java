package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerRef;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/** A leitura em lote que a fazenda usa para montar o nome do produtor: o contrato é o record, não a entidade. */
@DataJpaTest
@Import(ProducerLookupAdapter.class)
class ProducerLookupAdapterTest {

    @Autowired private ProducerLookupAdapter adapter;
    @Autowired private TestEntityManager em;

    @Test
    void returnsIdAndNameOfTheProducersOfTheIds_ignoringTheOnesThatDoNotExist() {
        ProducerJpaEntity first = producer("1");
        ProducerJpaEntity second = producer("2");

        List<ProducerRef> refs = adapter.findAllByIds(List.of(first.getId(), second.getId(), 987_654L));

        assertThat(refs).extracting(ProducerRef::id, ProducerRef::name)
                .containsExactlyInAnyOrder(tuple(first.getId(), first.getName()), tuple(second.getId(), second.getName()));
    }

    @Test
    void noIdsMeansNoResults() {
        assertThat(adapter.findAllByIds(List.of())).isEmpty();
    }

    private ProducerJpaEntity producer(String suffix) {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId("ana");
        producer.setName("Produtor " + suffix);
        producer.setEmail("p" + suffix + "@teste.com");
        producer.setDocument("doc-" + suffix);
        return em.persistAndFlush(producer);
    }
}
