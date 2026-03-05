package com.safralogic.backend.modules.operation.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.fixture.OperationFixture;

class OperationTest {

    @Test
    void should_CleanHarvestingFields_when_TypeIsPlanting() {
        // Arrange
        Operation operation = OperationFixture.validPlantingOperation();
        operation.setCropVariety("Soja"); // Deve ser limpo

        // Act
        operation.sanitizeFieldsByType();

        // Assert
        /**
         * Simulação de validação de negócio: Plantio não pode ter cultura de colheita.
         */
        assertThat(operation.getProductDescription()).isNotNull();
        assertThat(operation.getCropVariety()).isNull();
    }

    @Test
    void should_CleanPlantingFields_when_TypeIsHarvesting() {
        // Arrange
        Operation operation = OperationFixture.validHarvestingOperation();
        operation.setProductDescription("Semente"); // Deve ser limpo

        // Act
        operation.sanitizeFieldsByType();

        // Assert
        /**
         * Simulação de validação de negócio: Colheita não possui descrição de produto.
         */
        assertThat(operation.getCropVariety()).isNotNull();
        assertThat(operation.getProductDescription()).isNull();
    }
}
