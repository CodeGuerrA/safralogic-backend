package com.safralogic.backend.modules.farm.application.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.farm.application.service.*;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;

/**
 * Testes unitários para {@link FarmModuleFacadeImpl}.
 * Valida que cada operação é delegada corretamente para o Service
 * especializado.
 */
@ExtendWith(MockitoExtension.class)
class FarmModuleFacadeImplTest {

    @Mock
    private CreateFarmService createFarmService;

    @Mock
    private FindFarmService findFarmService;

    @Mock
    private ListFarmService listFarmService;

    @Mock
    private UpdateFarmService updateFarmService;

    @Mock
    private DeleteFarmService deleteFarmService;

    @InjectMocks
    private FarmModuleFacadeImpl facade;

    @Test
    @DisplayName("Deve delegar criação ao CreateFarmService")
    void should_delegate_to_create_service_when_creating() {
        // Arrange
        CreateFarmDomainRequest request = FarmFixture.validCreateDomainRequest();
        Farm expected = FarmFixture.validFarmWithId();
        when(createFarmService.execute(any())).thenReturn(expected);

        // Act
        Farm result = facade.createFarm(request);

        // Assert
        assertNotNull(result);
        assertEquals(expected.getId(), result.getId());
        verify(createFarmService, times(1)).execute(request);
    }

    @Test
    @DisplayName("Deve delegar busca ao FindFarmService")
    void should_delegate_to_find_service_when_finding() {
        // Arrange
        Farm expected = FarmFixture.validFarmWithId();
        when(findFarmService.execute(1L, "user-test")).thenReturn(expected);

        // Act
        Farm result = facade.findFarmById(1L, "user-test");

        // Assert
        assertNotNull(result);
        verify(findFarmService, times(1)).execute(1L, "user-test");
    }

    @Test
    @DisplayName("Deve delegar a busca com contagem de talhões para o caminho que responde")
    void should_delegate_find_with_field_count() {
        Farm expected = FarmFixture.validFarmWithId();
        when(findFarmService.executeWithFieldCount(1L, "user-test")).thenReturn(expected);

        assertSame(expected, facade.findFarmWithFieldCount(1L, "user-test"));
        verify(findFarmService, never()).execute(any(), any());
    }

    @Test
    @DisplayName("Deve delegar listagem ao ListFarmService")
    void should_delegate_to_list_service_when_listing() {
        // Arrange
        Page<Farm> expectedPage = new PageImpl<>(List.of(FarmFixture.validFarmWithId()));
        when(listFarmService.execute(1L, "user-test", PageRequest.of(0, 10))).thenReturn(expectedPage);

        // Act
        Page<Farm> result = facade.listFarms(1L, "user-test", PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        verify(listFarmService, times(1)).execute(1L, "user-test", PageRequest.of(0, 10));
    }

    @Test
    @DisplayName("Deve delegar atualização ao UpdateFarmService")
    void should_delegate_to_update_service_when_updating() {
        // Arrange
        UpdateFarmDomainRequest request = FarmFixture.validUpdateDomainRequest();
        Farm expected = FarmFixture.validFarmWithId();
        when(updateFarmService.execute(request)).thenReturn(expected);

        // Act
        Farm result = facade.updateFarm(request);

        // Assert
        assertNotNull(result);
        verify(updateFarmService, times(1)).execute(request);
    }

    @Test
    @DisplayName("Deve delegar soft delete ao DeleteFarmService")
    void should_delegate_to_delete_service_when_deleting() {
        // Act
        facade.deleteFarm(1L, "user-test");

        // Assert
        verify(deleteFarmService, times(1)).execute(1L, "user-test");
    }
}
