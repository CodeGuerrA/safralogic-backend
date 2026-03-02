package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;

/**
 * Testes de integração para o adaptador de persistência
 * {@link ProducerPersistenceAdapter}.
 * Valida a integração entre o domínio e a infraestrutura de banco de dados H2,
 * garantindo o correto funcionamento do mapeamento e das consultas no
 * repositório.
 */
@DataJpaTest
@Import({ com.safralogic.backend.SafraLogicBackendApplication.class, ProducerPersistenceAdapter.class,
        ProducerPersistenceMapperImpl.class })
class ProducerPersistenceAdapterTest {

    @Autowired
    private ProducerPersistenceAdapter adapter;

    /**
     * Valida a persistência física de um produtor no banco de dados.
     * Verifica o preenchimento automático de IDs e a integridade dos dados salvos
     * no H2.
     */
    @Test
    @DisplayName("Deve salvar um produtor no H2 com sucesso")
    void should_save_producer_successfully() {
        // Arrange
        Producer producer = ProducerFixture.validProducer();

        // Act
        Producer saved = adapter.save(producer);

        // Assert
        assertNotNull(saved.getId());
        assertEquals(producer.getName(), saved.getName());
        assertTrue(saved.isActive());
    }

    /**
     * Valida a recuperação de um produtor específico a partir de seu identificador
     * único.
     */
    @Test
    @DisplayName("Deve buscar um produtor por ID no H2")
    void should_find_producer_by_id() {
        // Arrange
        Producer producer = ProducerFixture.validProducer();
        Producer saved = adapter.save(producer);

        // Act
        Optional<Producer> found = adapter.findById(saved.getId());

        // Assert
        assertTrue(found.isPresent());
        assertEquals(saved.getId(), found.get().getId());
    }

    /**
     * Valida a execução de consultas paginadas de produtores ativos.
     * Garante que o adaptador retorne corretamente os resultados filtrados conforme
     * a paginação solicitada.
     */
    @Test
    @DisplayName("Deve listar produtores ativos com paginacao no H2")
    void should_list_active_producers() {
        // Arrange
        adapter.save(ProducerFixture.validProducer());

        // Act
        Page<Producer> page = adapter.findAll(PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
    }
}
