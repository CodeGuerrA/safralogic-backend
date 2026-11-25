package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.SafraLogicBackendApplication;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmCountsByProducerAdapter;

/**
 * Testes de integração para os adapters de persistência do módulo Producer.
 *
 * Testa {@link ProducerPersistenceAdapter} (escrita) e
 * {@link ProducerQueryAdapter} (leitura)
 * em conjunto, validando a integração com banco H2 em memória.
 */
@DataJpaTest
@Import({ ProducerFarmCountEnricher.class, FarmCountsByProducerAdapter.class, SafraLogicBackendApplication.class,
        ProducerPersistenceAdapter.class, ProducerQueryAdapter.class,
        ProducerPersistenceMapperImpl.class, ProducerMapperDetailsImpl.class,
        com.safralogic.backend.shared.sync.IfMatchPrecondition.class })
class ProducerPersistenceAdapterTest {

    @Autowired
    private ProducerPersistenceAdapter persistenceAdapter;

    @Autowired
    private ProducerQueryAdapter queryAdapter;

    /**
     * Valida a persistência física de um produtor no banco de dados.
     */
    @Test
    @DisplayName("Deve salvar um produtor no H2 com sucesso")
    void should_save_producer_successfully() {
        // Arrange
        Producer producer = Producer.builder()
                .name("João da Silva")
                .email("joao@test.com")
                .document("123.456.789-00")
                .documentType(com.safralogic.backend.modules.producer.domain.enums.DocumentType.CPF)
                .userId("user-test")
                .build();

        // Act
        Producer saved = persistenceAdapter.save(producer);

        // Assert
        assertNotNull(saved.getId());
        assertEquals(producer.getName(), saved.getName());
        assertTrue(saved.isActive());
    }

    /**
     * Valida a recuperação de um produtor específico por ID.
     */
    @Test
    @DisplayName("Deve buscar um produtor por ID no H2")
    void should_find_producer_by_id() {
        // Arrange
        Producer producer = Producer.builder()
                .name("João da Silva")
                .email("joao@test.com")
                .document("123.456.789-00")
                .documentType(com.safralogic.backend.modules.producer.domain.enums.DocumentType.CPF)
                .userId("user-test")
                .build();
        Producer saved = persistenceAdapter.save(producer);

        // Act
        Optional<Producer> found = queryAdapter.findById(saved.getId(), "user-test");

        // Assert
        assertTrue(found.isPresent());
        assertEquals(saved.getId(), found.get().getId());
    }

    /**
     * Valida a listagem paginada de produtores ativos.
     */
    @Test
    @DisplayName("Deve listar produtores ativos com paginacao no H2")
    void should_list_active_producers() {
        // Arrange
        Producer producer = Producer.builder()
                .name("João da Silva")
                .email("joao@test.com")
                .document("123.456.789-00")
                .documentType(com.safralogic.backend.modules.producer.domain.enums.DocumentType.CPF)
                .userId("user-test")
                .build();
        persistenceAdapter.save(producer);

        // Act
        PageResult<Producer> page = queryAdapter.findAll("user-test", new PageQuery(0, 10, List.of()));

        // Assert
        assertFalse(page.content().isEmpty());
        assertEquals(1, page.totalElements());
    }
}
