package com.safralogic.backend.modules.producer.domain.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

/**
 * Testes unitários para a entidade {@link Producer}.
 * Esta classe valida as regras de negócio e comportamentos internos da entidade
 * de domínio,
 * garantindo a integridade dos dados e das transições de estado do Produtor.
 */
class ProducerTest {

    /**
     * Valida o comportamento de desativação de um produtor.
     * Verifica se o estado de atividade do produtor é alterado corretamente para
     * inativo.
     */
    @Test
    @DisplayName("Deve desativar o produtor com sucesso")
    void should_deactivate_producer() {
        // Arrange
        Producer producer = ProducerFixture.validProducer();
        assertTrue(producer.isActive());

        // Act
        producer.deactivate();

        // Assert
        assertFalse(producer.isActive());
    }

    /**
     * Valida a atualização dos campos cadastrais do produtor.
     * Garante que os novos valores informados sejam refletidos corretamente nos
     * atributos da entidade.
     */
    @Test
    @DisplayName("Deve atualizar os campos do produtor com sucesso")
    void should_update_producer_fields() {
        // Arrange
        Producer producer = ProducerFixture.validProducer();
        String newName = "Maria Silva";
        String newEmail = "maria@email.com";

        // Act
        producer.update(newName, newEmail, "3411112222", "34988887777", "98765432100", DocumentType.CPF);

        // Assert
        assertEquals(newName, producer.getName());
        assertEquals(newEmail, producer.getEmail());
    }
}
