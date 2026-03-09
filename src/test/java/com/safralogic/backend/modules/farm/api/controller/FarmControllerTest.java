package com.safralogic.backend.modules.farm.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import com.safralogic.backend.modules.farm.api.dto.request.CreateFarmRequest;
import com.safralogic.backend.modules.farm.api.dto.response.FarmResponse;
import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapper;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;

/**
 * Testes unitários para {@link FarmController}.
 * Valida status codes e delegação para a Facade.
 */
@ExtendWith(MockitoExtension.class)
class FarmControllerTest {

    @Mock
    private FarmModuleFacade facade;

    @Mock
    private FarmApiMapper mapper;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private FarmController controller;

    @Test
    @DisplayName("Deve retornar 201 ao criar uma fazenda válida")
    void should_return_201_when_creating_valid_farm() {
        // Arrange
        CreateFarmRequest request = FarmFixture.validCreateRequest();
        Farm farm = FarmFixture.validFarmWithId();
        FarmResponse response = FarmFixture.validResponse();

        when(authentication.getName()).thenReturn("user-test");
        when(facade.createFarm(any())).thenReturn(farm);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<FarmResponse> result = controller.createFarm(request, authentication);

        // Assert
        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(response.id(), java.util.Objects.requireNonNull(result.getBody()).id());
        verify(facade, times(1)).createFarm(any());
    }

    @Test
    @DisplayName("Deve retornar 200 ao buscar fazenda por ID")
    void should_return_200_when_finding_farm_by_id() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        FarmResponse response = FarmFixture.validResponse();

        when(authentication.getName()).thenReturn("user-test");
        when(facade.findFarmById(1L, "user-test")).thenReturn(farm);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<FarmResponse> result = controller.findFarmById(1L, authentication);

        // Assert
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(response.id(), java.util.Objects.requireNonNull(result.getBody()).id());
        verify(facade, times(1)).findFarmById(1L, "user-test");
    }

    @Test
    @DisplayName("Deve retornar 204 ao deletar fazenda")
    void should_return_204_when_deleting_farm() {
        when(authentication.getName()).thenReturn("user-test");

        // Act
        ResponseEntity<Void> result = controller.deleteFarm(1L, authentication);

        // Assert
        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade, times(1)).deleteFarm(1L, "user-test");
    }
}
