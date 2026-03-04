package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;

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

/**
 * Testes de integração para os adapters de persistência do módulo Farm.
 *
 * Testa {@link FarmPersistenceAdapter} (escrita) e {@link FarmQueryAdapter}
 * (leitura)
 * em conjunto, pois ambos atuam sobre o mesmo repositório JPA.
 *
 * Valida a integração com banco H2 em memória, garantindo correto funcionamento
 * do mapeamento, queries e soft delete via @SQLRestriction.
 */
@DataJpaTest
@Import({ com.safralogic.backend.SafraLogicBackendApplication.class,
        FarmPersistenceAdapter.class, FarmQueryAdapter.class,
        FarmPersistenceMapperImpl.class })
class FarmPersistenceAdapterTest {

    @Autowired
    private FarmPersistenceAdapter persistenceAdapter;

    @Autowired
    private FarmQueryAdapter queryAdapter;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    @DisplayName("Deve salvar uma fazenda no H2 com sucesso")
    void should_save_farm_successfully() {
        // Arrange
        Farm farm = FarmFixture.validFarm();

        // Act
        Farm saved = persistenceAdapter.save(farm);

        // Assert
        assertNotNull(saved.getId());
        assertEquals(farm.getName(), saved.getName());
        assertEquals(farm.getCity(), saved.getCity());
        assertEquals(farm.getState(), saved.getState());
        assertTrue(saved.isActive());
    }

    @Test
    @DisplayName("Deve buscar uma fazenda por ID no H2")
    void should_find_farm_by_id() {
        // Arrange
        Farm farm = FarmFixture.validFarm();
        Farm saved = persistenceAdapter.save(farm);

        // Act
        Optional<Farm> found = queryAdapter.findById(saved.getId());

        // Assert
        assertTrue(found.isPresent());
        assertEquals(saved.getId(), found.get().getId());
    }

    @Test
    @DisplayName("Deve ocultar fazenda desativada nas queries (soft delete + @SQLRestriction)")
    void should_not_find_inactive_farm_after_soft_delete() {
        // Arrange — salva fazenda ativa
        Farm farm = FarmFixture.validFarm();
        Farm saved = persistenceAdapter.save(farm);

        // Act — soft delete via deactivate() + save()
        saved.deactivate();
        persistenceAdapter.save(saved);

        // Força flush no banco e invalida o cache de primeiro nível do Hibernate
        // para garantir que o próximo SELECT vai ao banco real (não ao cache L1)
        testEntityManager.flush();
        testEntityManager.clear();

        // Assert — @SQLRestriction deve ocultar o registro com active=false
        Optional<Farm> found = queryAdapter.findById(saved.getId());
        assertFalse(found.isPresent());
    }

    @Test
    @DisplayName("Deve listar fazendas ativas de um produtor com paginação")
    void should_list_active_farms_by_producer_id() {
        // Arrange
        persistenceAdapter.save(FarmFixture.validFarm());

        // Act
        Page<Farm> page = queryAdapter.findAllByProducerId(1L, PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
    }
}
