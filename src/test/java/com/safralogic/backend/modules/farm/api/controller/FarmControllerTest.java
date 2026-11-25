package com.safralogic.backend.modules.farm.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import com.safralogic.backend.modules.farm.api.dto.request.CreateFarmRequest;
import com.safralogic.backend.modules.farm.api.dto.request.UpdateFarmLocationRequest;
import com.safralogic.backend.modules.farm.api.dto.response.FarmResponse;
import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapper;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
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
    private Jwt jwt;

    @InjectMocks
    private FarmController controller;

    @Test
    @DisplayName("Deve retornar 201 ao criar uma fazenda válida")
    void should_return_201_when_creating_valid_farm() {
        // Arrange
        CreateFarmRequest request = FarmFixture.validCreateRequest();
        Farm farm = FarmFixture.validFarmWithId();
        FarmResponse response = FarmFixture.validResponse();

        when(jwt.getSubject()).thenReturn("user-test");
        when(facade.createFarm(any())).thenReturn(farm);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<FarmResponse> result = controller.createFarm(request, jwt);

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

        when(jwt.getSubject()).thenReturn("user-test");
        when(facade.findFarmWithFieldCount(1L, "user-test")).thenReturn(farm);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<FarmResponse> result = controller.findFarmById(1L, jwt);

        // Assert
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(response.id(), java.util.Objects.requireNonNull(result.getBody()).id());
        verify(facade, times(1)).findFarmWithFieldCount(1L, "user-test");
    }

    @Test
    @DisplayName("Deve retornar 204 ao deletar fazenda")
    void should_return_204_when_deleting_farm() {
        when(jwt.getSubject()).thenReturn("user-test");

        // Act
        ResponseEntity<Void> result = controller.deleteFarm(1L, jwt);

        // Assert
        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade, times(1)).deleteFarm(1L, "user-test");
    }

    @Test
    @DisplayName("Deve retornar 200 ao atualizar a localização da fazenda")
    void updateFarmLocation_validRequest_returns200() {
        // Arrange
        UpdateFarmLocationRequest request = new UpdateFarmLocationRequest(-13.452134, -56.089201);
        Farm farm = FarmFixture.validFarmWithId();
        FarmResponse expected = FarmFixture.validResponse();

        when(jwt.getSubject()).thenReturn("user-test");
        when(facade.updateFarmLocation(any())).thenReturn(farm);
        when(mapper.toResponse(farm)).thenReturn(expected);

        // Act
        ResponseEntity<FarmResponse> result = controller.updateFarmLocation(1L, request, jwt);

        // Assert
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());

        // O controller é o único ponto que move lat/lon e userId posicionalmente
        // para o DTO de domínio — any() deixaria passar troca lat↔lon ou userId
        // errado sem nenhum teste reclamar.
        ArgumentCaptor<UpdateFarmLocationDomainRequest> captor = ArgumentCaptor
                .forClass(UpdateFarmLocationDomainRequest.class);
        verify(facade).updateFarmLocation(captor.capture());
        UpdateFarmLocationDomainRequest captured = captor.getValue();
        assertEquals(1L, captured.id());
        assertEquals(-13.452134, captured.latitude());
        assertEquals(-56.089201, captured.longitude());
        assertEquals("user-test", captured.userId());
    }
}
