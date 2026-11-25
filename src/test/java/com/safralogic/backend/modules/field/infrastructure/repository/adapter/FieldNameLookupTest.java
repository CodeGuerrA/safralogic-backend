package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.port.FieldContextByNameReader;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.shared.CrossModulePortsTestConfig;

/**
 * As duas buscas pelo nome que atravessam o módulo de fazendas: o talhão pelo nome dele (a operação por talhão) e
 * o talhão pelo nome da fazenda. Ambas só enxergam o que é do usuário, sem diferenciar maiúsculas.
 */
@DataJpaTest
@Import(CrossModulePortsTestConfig.class)
class FieldNameLookupTest {

    @Autowired private FieldContextByNameReader byName;
    @Autowired private FieldListPort lister;
    @Autowired private TestEntityManager em;

    @BeforeEach
    void setup() {
        field("ana", "Fazenda Boa Vista", "Talhão Norte");
        field("ana", "Fazenda Boa Vista", "Talhão Sul");
        field("ana", "Sítio Alvorada", "Gleba Leste");
        field("bruno", "Fazenda Boa Vista", "Talhão Norte");
    }

    @Test
    void contextsByIdentification_matchPartOfTheNameIgnoringCase_andOnlyOfTheOwner() {
        List<FieldContext> result = byName.findContextsByOwnerAndIdentification("ana", "talhão");

        assertThat(result).extracting(FieldContext::fieldName).containsExactlyInAnyOrder("Talhão Norte", "Talhão Sul");
        assertThat(result).allSatisfy(context -> assertThat(context.userId()).isEqualTo("ana"));
        assertThat(byName.findContextsByOwnerAndIdentification("ana", "GLEBA"))
                .extracting(FieldContext::farmName).containsExactly("Sítio Alvorada");
        assertThat(byName.findContextsByOwnerAndIdentification("carla", "talhão")).isEmpty();
    }

    @Test
    void fieldsByFarmName_matchPartOfTheFarmNameIgnoringCase_andOnlyOfTheOwner() {
        List<FieldResponseDetails> result = lister.findByFarmName("boa vista", "ana");

        assertThat(result).hasSize(2);
        assertThat(lister.findByFarmName("alvorada", "ana")).hasSize(1);
        assertThat(lister.findByFarmName("alvorada", "bruno")).isEmpty();
    }

    private void field(String userId, String farmName, String identification) {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId(userId);
        producer.setEmail(userId + identification + farmName + "@teste.com");
        producer.setDocument("doc-" + userId + identification + farmName);
        producer = em.persistAndFlush(producer);
        FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name(farmName).city("C").state("ST")
                .producerId(producer.getId()).userId(userId).active(true).build());
        em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification(identification)
                .area(BigDecimal.TEN).soilType("S").active(true).build());
    }
}
