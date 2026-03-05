package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

@DataJpaTest
@Import({ FarmPersistenceAdapter.class, FarmQueryAdapter.class, FarmPersistenceMapperImpl.class })
class FarmPersistenceAdapterTest {

    @Autowired
    private FarmPersistenceAdapter persistenceAdapter;

    @Autowired
    private FarmQueryAdapter queryAdapter;

    @Autowired
    private TestEntityManager testEntityManager;

    private Long producerId;

    @BeforeEach
    void setup() {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer = testEntityManager.persistAndFlush(producer);
        producerId = producer.getId();
    }

    private Farm createValidFarm() {
        Farm base = FarmFixture.validFarm();
        return Farm.builder()
                .name(base.getName())
                .city(base.getCity())
                .state(base.getState())
                .producerId(producerId)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Deve salvar uma fazenda no H2 com sucesso")
    void should_save_farm_successfully() {
        // Arrange
        Farm farm = createValidFarm();

        // Act
        Farm saved = persistenceAdapter.save(farm);

        // Assert
        assertNotNull(saved.getId());
        assertEquals(farm.getName(), saved.getName());
        assertEquals(producerId, saved.getProducerId());
    }

    @Test
    @DisplayName("Deve buscar uma fazenda por ID no H2")
    void should_find_farm_by_id() {
        // Arrange
        Farm saved = persistenceAdapter.save(createValidFarm());

        // Act
        Optional<Farm> found = queryAdapter.findById(saved.getId());

        // Assert
        assertTrue(found.isPresent());
        assertEquals(saved.getId(), found.get().getId());
    }

    @Test
    @DisplayName("Deve ocultar fazenda desativada nas queries (soft delete + @SQLRestriction)")
    void should_not_find_inactive_farm_after_soft_delete() {
        // Arrange
        Farm saved = persistenceAdapter.save(createValidFarm());

        // Act
        saved.deactivate();
        persistenceAdapter.save(saved);

        testEntityManager.flush();
        testEntityManager.clear();

        // Assert
        Optional<Farm> found = queryAdapter.findById(saved.getId());
        assertFalse(found.isPresent());
    }

    @Test
    @DisplayName("Deve listar fazendas ativas de um produtor com paginação")
    void should_list_active_farms_by_producer_id() {
        // Arrange
        persistenceAdapter.save(createValidFarm());

        // Act
        Page<Farm> page = queryAdapter.findAllByProducerId(producerId, PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
    }
}
