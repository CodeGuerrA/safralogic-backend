package com.safralogic.backend.modules.operation.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

class OperationTest {

    @Test
    void cycleId_should_be_Long() {
        Operation op = Operation.builder()
                .fieldId(1L)
                .cycleId(42L)
                .build();

        assertThat(op.getCycleId()).isEqualTo(42L);
        assertThat(op.getCycleId()).isInstanceOf(Long.class);
    }


    @Test
    void should_CleanHarvestingFields_when_TypeIsPlanting() {
        // Arrange
        Operation operation = Operation.builder()
                .type(OperationType.PLANTING)
                .productDescription("Semente")
                .cropVariety("Soja") // Deve ser limpo
                .build();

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
        Operation operation = Operation.builder()
                .type(OperationType.HARVESTING)
                .cropVariety("Soja")
                .productDescription("Semente") // Deve ser limpo
                .build();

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
