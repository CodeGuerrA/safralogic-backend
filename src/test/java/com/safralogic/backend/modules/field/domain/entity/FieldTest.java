package com.safralogic.backend.modules.field.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;

class FieldTest {

    @Test
    void should_updateFieldData_when_validData() {
        // Arrange
        Field field = Field.builder()
                .id(1L)
                .identification("Gleba A")
                .area(new BigDecimal("100.0"))
                .build();

        // Act
        field.update("Gleba B", new BigDecimal("150.0"), "Soja", "Argiloso");

        // Assert
        assertThat(field.getIdentification()).isEqualTo("Gleba B");
        assertThat(field.getArea()).isEqualTo(new BigDecimal("150.0"));
        assertThat(field.getUpdatedAt()).isNotNull();
    }

    @Test
    void should_throwException_when_areaIsNegative() {
        // Arrange
        Field field = Field.builder().id(1L).build();

        BigDecimal negativeArea = new BigDecimal("-10.0");

        // Act & Assert
        assertThrows(FieldBusinessException.class,
                () -> field.update("Gleba B", negativeArea, "Soja", "Argiloso"));
    }
}
