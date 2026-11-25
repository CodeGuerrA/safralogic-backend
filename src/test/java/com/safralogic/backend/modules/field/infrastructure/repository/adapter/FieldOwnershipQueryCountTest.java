package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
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

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;
import com.safralogic.backend.modules.field.domain.port.FieldContextReader;
import com.safralogic.backend.modules.field.domain.port.FieldOwnershipReader;
import com.safralogic.backend.modules.field.domain.port.OwnedFieldIdsReader;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.shared.CrossModulePortsTestConfig;

/**
 * O custo da fronteira entre módulos, medido: sem a junção, o dono do talhão vem de consultas separadas às
 * portas dos outros módulos. O número de consultas é fixo, não cresce com a quantidade de fazendas ou
 * talhões do usuário, e os valores abaixo são os registrados no README (seção "Decisões e limitações").
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import(CrossModulePortsTestConfig.class)
class FieldOwnershipQueryCountTest {

    @Autowired private OwnedFieldIdsReader ownedFieldIds;
    @Autowired private FieldOwnershipReader fieldOwnership;
    @Autowired private FieldContextReader contexts;
    @Autowired private TestEntityManager em;
    @Autowired private EntityManager entityManager;

    private Long firstFieldId;
    private Statistics statistics;

    @BeforeEach
    void setup() {
        // Três fazendas e seis talhões do mesmo dono: o número de consultas não pode depender dessas quantidades.
        for (int farmNumber = 1; farmNumber <= 3; farmNumber++) {
            ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
            producer.setId(null);
            producer.setUserId("ana");
            producer.setEmail("ana" + farmNumber + "@teste.com");
            producer.setDocument("doc-ana-" + farmNumber);
            producer = em.persistAndFlush(producer);
            FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name("Fazenda " + farmNumber).city("C")
                    .state("ST").producerId(producer.getId()).userId("ana").active(true).build());
            for (int fieldNumber = 1; fieldNumber <= 2; fieldNumber++) {
                Long id = em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId())
                        .identification("T" + farmNumber + fieldNumber).area(BigDecimal.TEN).soilType("S").active(true)
                        .build()).getId();
                firstFieldId = firstFieldId == null ? id : firstFieldId;
            }
        }
        em.clear();
        statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
    }

    @Test
    void ownedFieldIds_takesTwoQueries_farmIdsThenFieldIds() {
        List<Long> ids = ownedFieldIds.findOwnedFieldIds("ana");

        assertThat(ids).hasSize(6);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void isFieldOwnedBy_takesTwoQueries_fieldThenItsFarm() {
        assertThat(fieldOwnership.isFieldOwnedBy(firstFieldId, "ana")).isTrue();
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void contextsByOwner_takeThreeQueries_farmsProducersThenFields() {
        List<FieldContext> result = contexts.findContextsByOwner("ana");

        assertThat(result).hasSize(6).allSatisfy(context -> assertThat(context.producerName()).isNotBlank());
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
    }

    @Test
    void contextsByIds_takeThreeQueries_fieldsFarmsThenProducers() {
        List<FieldContext> result = contexts.findContextsByIds(List.of(firstFieldId));

        assertThat(result).hasSize(1);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
    }
}
