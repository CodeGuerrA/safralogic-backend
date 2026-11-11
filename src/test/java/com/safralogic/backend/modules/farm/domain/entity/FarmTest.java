package com.safralogic.backend.modules.farm.domain.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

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


    @Test
    @DisplayName("Deve gravar latitude e longitude ao chamar updateLocation")
    void updateLocation_validCoordinates_savesLatitudeLongitude() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act
        farm.updateLocation(-13.452134, -56.089201);

        // Assert
        assertEquals(-13.452134, farm.getLatitude());
        assertEquals(-56.089201, farm.getLongitude());
    }

    @Test
    @DisplayName("Deve reportar hasLocation=true quando as duas coordenadas existem")
    void hasLocation_bothCoordinatesPresent_returnsTrue() {
        // Arrange
        Farm farm = Farm.builder().latitude(-13.452134).longitude(-56.089201).build();

        // Assert
        assertTrue(farm.hasLocation());
    }

    @Test
    @DisplayName("Deve reportar hasLocation=false quando falta a latitude")
    void hasLocation_nullLatitude_returnsFalse() {
        // Arrange
        Farm farm = Farm.builder().longitude(-56.089201).build();

        // Assert
        assertFalse(farm.hasLocation());
    }

    @Test
    @DisplayName("Deve recusar latitude fora da faixa -90..90")
    void updateLocation_latitudeOutOfRange_throwsIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(91.0, -56.089201));
    }

    @Test
    @DisplayName("Deve recusar longitude fora da faixa -180..180")
    void updateLocation_longitudeOutOfRange_throwsIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(-13.452134, 181.0));
    }


    @Test
    @DisplayName("Deve aceitar as coordenadas nos extremos exatos da faixa (-90, 90, -180, 180)")
    void updateLocation_boundaryCoordinates_naoLancaExcecao() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert — trava contra um futuro aperto de < / > para <= / >=
        assertDoesNotThrow(() -> farm.updateLocation(-90.0, -180.0));
        assertDoesNotThrow(() -> farm.updateLocation(90.0, 180.0));
    }

    @Test
    @DisplayName("Deve recusar coordenada pela metade — latitude sem longitude")
    void updateLocation_nullLongitude_throwsIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(-13.452134, null));
    }

    @Test
    @DisplayName("Deve recusar coordenada NaN, que escapa da comparação ingênua de faixa")
    void updateLocation_nanCoordinates_throwsIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(Double.NaN, -56.089201));
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(-13.452134, Double.NaN));
    }
}
