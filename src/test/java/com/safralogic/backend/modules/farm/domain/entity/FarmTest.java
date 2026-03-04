package com.safralogic.backend.modules.farm.domain.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários para os métodos de negócio de {@link Farm}.
 */
class FarmTest {

    @Test
    @DisplayName("Deve desativar a fazenda ao chamar deactivate")
    void should_deactivate_farm_when_deactivate_called() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").active(true).build();

        // Act
        farm.deactivate();

        // Assert
        assertFalse(farm.isActive());
    }

    @Test
    @DisplayName("Deve atualizar os campos da fazenda via update")
    void should_update_farm_fields_when_update_called() {
        // Arrange
        Farm farm = Farm.builder()
                .name("Nome Original")
                .city("Cidade Original")
                .state("MG")
                .build();

        // Act
        farm.update("Novo Nome", "Nova Cidade", "SP");

        // Assert
        assertEquals("Novo Nome", farm.getName());
        assertEquals("Nova Cidade", farm.getCity());
        assertEquals("SP", farm.getState());
    }

    @Test
    @DisplayName("Deve criar fazenda como ativa por padrão via builder")
    void should_create_farm_as_active_by_default() {
        // Arrange & Act
        Farm farm = Farm.builder().name("Fazenda Teste").build();

        // Assert
        assertTrue(farm.isActive());
    }
}
