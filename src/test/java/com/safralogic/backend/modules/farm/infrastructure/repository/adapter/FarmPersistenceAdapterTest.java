package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldCountsByFarmAdapter;

@DataJpaTest
@Import({ FarmFieldCountEnricher.class, FieldCountsByFarmAdapter.class, FarmPersistenceAdapter.class, FarmQueryAdapter.class, FarmPersistenceMapperImpl.class,
        FarmDetailsMapperImpl.class, com.safralogic.backend.shared.sync.IfMatchPrecondition.class })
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
        ProducerJpaEntity producer = ProducerJpaEntity.builder()
                .name("Produtor Teste")
                .email("produtor@test.com")
                .document("12345678901")
                .documentType(DocumentType.CPF)
                .userId("user-test")
                .active(true)
                .build();
        producer = testEntityManager.persistAndFlush(producer);
        producerId = producer.getId();
    }

    private Farm createValidFarm() {
        return Farm.builder()
                .name("Fazenda Boa Vista")
                .city("Uberlândia")
                .state("MG")
                .producerId(producerId)
                .userId("user-test")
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
    @DisplayName("Lista as fazendas do usuário sem limite de página, como o estoque pede")
    void should_list_all_farms_of_user_when_query_is_unpaged() {
        Farm saved = persistenceAdapter.save(createValidFarm());

        var result = queryAdapter.listAll(null, "user-test",
                com.safralogic.backend.shared.pagination.PageQuery.unpaged(java.util.List.of()));

        assertEquals(java.util.List.of(saved.getId()), result.content().stream().map(Farm::getId).toList());
    }

    @Test
    @DisplayName("Deve buscar uma fazenda por ID no H2")
    void should_find_farm_by_id() {
        // Arrange
        Farm saved = persistenceAdapter.save(createValidFarm());

        // Act
        Optional<Farm> found = queryAdapter.findById(saved.getId(), "user-test");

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
        Optional<Farm> found = queryAdapter.findById(saved.getId(), "user-test");
        assertFalse(found.isPresent());
    }

    @Test
    @DisplayName("Deve listar fazendas ativas de um produtor com paginação")
    void should_list_active_farms_by_producer_id() {
        // Arrange
        persistenceAdapter.save(createValidFarm());

        // Act
        PageResult<Farm> page = queryAdapter.listAll(producerId, "user-test", new PageQuery(0, 10, List.of()));

        // Assert
        assertFalse(page.content().isEmpty());
        assertEquals(1, page.totalElements());
    }

    @Test
    @DisplayName("Deve persistir e recuperar a coordenada da fazenda")
    void save_farmWithLocation_savesAndReadsCoordinate() {
        // Arrange
        Farm farm = createValidFarm();
        farm.updateLocation(-13.452134, -56.089201);

        // Act
        Farm saved = persistenceAdapter.save(farm);

        // Força ida ao banco: sem isto o assert leria o objeto ainda em memória
        // e passaria mesmo que a coluna não existisse.
        testEntityManager.flush();
        testEntityManager.clear();

        Optional<Farm> found = queryAdapter.findById(saved.getId(), "user-test");

        // Assert
        assertTrue(found.isPresent());
        assertEquals(-13.452134, found.get().getLatitude());
        assertEquals(-56.089201, found.get().getLongitude());
        assertTrue(found.get().hasLocation());
    }

    @Test
    @DisplayName("Deve manter a fazenda sem coordenada quando ela não foi localizada")
    void save_farmWithoutLocation_keepsNullCoordinate() {
        // Arrange
        Farm farm = createValidFarm();

        // Act
        Farm saved = persistenceAdapter.save(farm);
        testEntityManager.flush();
        testEntityManager.clear();

        Optional<Farm> found = queryAdapter.findById(saved.getId(), "user-test");

        // Assert
        assertTrue(found.isPresent());
        assertNull(found.get().getLatitude());
        assertNull(found.get().getLongitude());
        assertFalse(found.get().hasLocation());
    }
}
