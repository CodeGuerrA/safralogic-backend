package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * Ids dos talhões do dono que casam com o texto (a busca dos relatórios): sem diferenciar maiúsculas nem
 * acentos, curinga do LIKE vale como letra, e talhão de outra pessoa ou excluído nunca entra.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FieldQueryAdapter.class, FieldPersistenceMapperImpl.class, FieldMapperDetailsImpl.class })
class FieldIdSearchTest {

    @Autowired private FieldQueryAdapter adapter;
    @Autowired private FieldRepository repository;
    @Autowired private TestEntityManager em;

    private FieldJpaEntity anaField;
    private FieldJpaEntity brunoField;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        anaField = fieldOf("ana", "Talhão Açaí Norte", true);
        brunoField = fieldOf("bruno", "Talhão Açaí Norte", true);
        fieldOf("ana", "Açaí Excluído", false);
        em.clear();
    }

    private FieldJpaEntity fieldOf(String userId, String identification, boolean active) {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId(userId);
        producer.setEmail(java.util.UUID.randomUUID() + "@teste.com");
        producer.setDocument("doc-" + java.util.UUID.randomUUID());
        producer = em.persistAndFlush(producer);
        FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name("Fazenda").city("C").state("ST")
                .producerId(producer.getId()).userId(userId).active(true).build());
        return em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification(identification)
                .area(BigDecimal.TEN).soilType("S").active(active).build());
    }

    @Test
    void findIdsByOwnerAndIdentification_termWithoutAccent_ignoraCaixaEAcento() {
        assertThat(adapter.findIdsByOwnerAndIdentification("ana", "acai")).containsExactly(anaField.getId());
        assertThat(adapter.findIdsByOwnerAndIdentification("ana", "AÇAÍ norte")).containsExactly(anaField.getId());
    }

    @Test
    void findIdsByOwnerAndIdentification_sameNameOfAnotherOwner_naoEntra() {
        assertThat(adapter.findIdsByOwnerAndIdentification("bruno", "acai")).containsExactly(brunoField.getId());
        assertThat(adapter.findIdsByOwnerAndIdentification("carla", "acai")).isEmpty();
    }

    @Test
    void findIdsByOwnerAndIdentification_percentOrUnderscore_valeComoLetra() {
        assertThat(adapter.findIdsByOwnerAndIdentification("ana", "%")).isEmpty();
        assertThat(adapter.findIdsByOwnerAndIdentification("ana", "_")).isEmpty();
        assertThat(adapter.findIdsByOwnerAndIdentification("ana", "' OR 1=1 --")).isEmpty();
    }
}
