package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/** Talhão, fazenda e dono por id (rotina de alertas): cada talhão traz o dono da própria fazenda; inativo some. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FieldQueryAdapter.class, FieldPersistenceMapperImpl.class, FieldMapperDetailsImpl.class })
class FieldOwnerSummariesTest {

    @Autowired private FieldQueryAdapter adapter;
    @Autowired private FieldRepository repository;
    @Autowired private TestEntityManager em;

    private FieldJpaEntity anaField;
    private FieldJpaEntity brunoField;
    private FieldJpaEntity inactiveField;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        anaField = fieldOf("ana", "Fazenda da Ana", "Norte", true);
        brunoField = fieldOf("bruno", "Fazenda do Bruno", "Sul", true);
        inactiveField = fieldOf("ana", "Fazenda da Ana", "Excluído", false);
        em.clear();
    }

    private FieldJpaEntity fieldOf(String userId, String farmName, String identification, boolean active) {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId(userId);
        producer.setEmail(java.util.UUID.randomUUID() + "@teste.com");
        producer.setDocument("doc-" + java.util.UUID.randomUUID());
        producer = em.persistAndFlush(producer);
        FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name(farmName).city("C").state("ST")
                .producerId(producer.getId()).userId(userId).active(true).build());
        return em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification(identification)
                .area(BigDecimal.TEN).soilType("S").active(active).build());
    }

    @Test
    void twoOwners_eachFieldCarriesItsOwnFarmAndOwner() {
        List<FieldOwnerSummary> found = adapter.findOwnerSummariesByIds(List.of(anaField.getId(), brunoField.getId()));

        assertThat(found).extracting(FieldOwnerSummary::fieldName, FieldOwnerSummary::farmName, FieldOwnerSummary::userId)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Norte", "Fazenda da Ana", "ana"),
                        org.assertj.core.groups.Tuple.tuple("Sul", "Fazenda do Bruno", "bruno"));
    }

    @Test
    void inactiveField_isLeftOut() {
        assertThat(adapter.findOwnerSummariesByIds(List.of(anaField.getId(), inactiveField.getId())))
                .extracting(FieldOwnerSummary::fieldName).containsExactly("Norte");
    }

    @Test
    void emptyAndUnknownIds_giveNothing() {
        assertThat(adapter.findOwnerSummariesByIds(List.of())).isEmpty();
        assertThat(adapter.findOwnerSummariesByIds(List.of(999_999L))).isEmpty();
    }

    @Test
    void moreIdsThanOneBatch_isSplit_andStillFindsTheRealOnes() {
        List<Long> ids = new ArrayList<>(LongStream.rangeClosed(900_000L, 901_500L).boxed().toList());
        ids.add(anaField.getId());
        ids.add(brunoField.getId());

        assertThat(adapter.findOwnerSummariesByIds(ids)).hasSize(2);
    }

    @Test
    void byUser_returnsOnlyThatUsersActiveFields() {
        assertThat(adapter.findOwnerSummariesByUser("ana")).extracting(FieldOwnerSummary::fieldName, FieldOwnerSummary::userId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Norte", "ana"));
        assertThat(adapter.findOwnerSummariesByUser("bruno")).extracting(FieldOwnerSummary::fieldName).containsExactly("Sul");
        assertThat(adapter.findOwnerSummariesByUser("carla")).isEmpty();
    }
}
