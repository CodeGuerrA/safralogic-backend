package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FieldPersistenceAdapter.class, FieldPersistenceMapperImpl.class,
        com.safralogic.backend.shared.sync.IfMatchPrecondition.class })
class FieldPersistenceAdapterTest {

    @Autowired
    private FieldPersistenceAdapter adapter;

    @Autowired
    private FieldRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private Long farmId;

    @BeforeEach
    void setup() {
        repository.deleteAll();

        // Persistir Producer
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId("user-test");
        producer = entityManager.persistAndFlush(producer);

        // Persistir Farm
        FarmJpaEntity farm = FarmJpaEntity.builder()
                .id(null)
                .name("Fazenda Teste")
                .city("Uberlândia")
                .state("MG")
                .producerId(producer.getId())
                .userId("user-test")
                .active(true)
                .build();
        farm = entityManager.persistAndFlush(farm);
        farmId = farm.getId();
    }

    @Test
    void should_save_newField() {
        Field field = Field.builder()
                .farmId(farmId)
                .identification("Gleba Nova")
                .area(new BigDecimal("100.5"))
                .soilType("Argiloso")
                .active(true)
                .build();

        Field savedField = adapter.save(field);

        assertThat(savedField.getId()).isNotNull();
        assertThat(savedField.getIdentification()).isEqualTo("Gleba Nova");

        Optional<FieldJpaEntity> entity = repository.findById(savedField.getId());
        assertThat(entity).isPresent();
    }

    @Test
    void should_update_existingField() {
        Field fieldToUpdate = Field.builder()
                .farmId(farmId)
                .identification("T1 Alterado")
                .area(BigDecimal.TEN)
                .soilType("A")
                .active(true)
                .build();

        Field saved = adapter.save(fieldToUpdate);

        saved.update("T2 Novo", saved.getArea(), saved.getCurrentCrop(), saved.getSoilType());
        Field updated = adapter.update(saved);

        assertThat(updated.getIdentification()).isEqualTo("T2 Novo");
        assertThat(updated.getId()).isEqualTo(saved.getId());
        assertThat(updated.getUpdatedAt()).isNotNull();
    }

    @Test
    void should_throwPersistenceException_on_error() {
        Field invalidField = Field.builder().farmId(null).identification("Test").build();
        assertThrows(FieldBusinessException.class, () -> adapter.save(invalidField));
    }
}
