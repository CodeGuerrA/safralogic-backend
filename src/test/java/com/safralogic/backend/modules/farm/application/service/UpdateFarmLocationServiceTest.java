package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;

/**
 * Testes unitários para {@link UpdateFarmLocationService}.
 */
@ExtendWith(MockitoExtension.class)
class UpdateFarmLocationServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private FarmUpdatePort updatePort;

    @InjectMocks
    private UpdateFarmLocationService service;

    @Test
    @DisplayName("Deve gravar a coordenada quando a fazenda existe e é do usuário")
    void updateLocation_validCoordinates_savesLatitudeLongitude() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        UpdateFarmLocationDomainRequest request =
                new UpdateFarmLocationDomainRequest(1L, -13.452134, -56.089201, "user-test");
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(updatePort.update(any(Farm.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Farm result = service.execute(request);

        // Assert
        assertEquals(-13.452134, result.getLatitude());
        assertEquals(-56.089201, result.getLongitude());
        assertTrue(result.hasLocation());
        verify(updatePort).update(farm);
    }

    @Test
    @DisplayName("Deve lançar 404 quando a fazenda é de outro dono")
    void updateLocation_otherOwnerFarm_throwsFarmNotFound() {
        // Arrange
        UpdateFarmLocationDomainRequest request =
                new UpdateFarmLocationDomainRequest(1L, -13.452134, -56.089201, "outro-user");
        when(findPort.findById(1L, "outro-user")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> service.execute(request));
        verify(updatePort, never()).update(any(Farm.class));
    }

    @Test
    @DisplayName("Deve recusar coordenada fora de faixa antes de persistir")
    void updateLocation_latitudeOutOfRange_throwsIllegalArgument() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        UpdateFarmLocationDomainRequest request =
                new UpdateFarmLocationDomainRequest(1L, 91.0, -56.089201, "user-test");
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> service.execute(request));
        verify(updatePort, never()).update(any(Farm.class));
    }
}
