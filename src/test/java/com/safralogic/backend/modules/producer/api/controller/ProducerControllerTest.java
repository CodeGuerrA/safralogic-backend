package com.safralogic.backend.modules.producer.api.controller;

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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.safralogic.backend.modules.producer.api.dto.request.CreateProducerRequest;
import com.safralogic.backend.modules.producer.api.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.api.mapper.ProducerApiMapper;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;

@ExtendWith(MockitoExtension.class)
class ProducerControllerTest {

    @Mock
    private ProducerModuleFacade facade;

    @Mock
    private ProducerApiMapper mapper;

    @Mock
    private JwtAuthenticationToken authentication;

    @InjectMocks
    private ProducerController controller;

    @Test
    @DisplayName("Deve retornar 201 ao criar um produtor valido")
    void should_return_201_when_creating_valid_producer() {
        // Arrange
        CreateProducerRequest request = ProducerFixture.validCreateRequest();
        Producer producer = ProducerFixture.validProducerWithId();
        ProducerResponse response = ProducerFixture.validResponse();

        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn("user-id-123");
        when(authentication.getToken()).thenReturn(jwt);
        when(authentication.getName()).thenReturn("user-test");
        when(facade.createProducer(any())).thenReturn(producer);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<ProducerResponse> result = controller.createProducer(request, authentication);

        // Assert
        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(response.id(), java.util.Objects.requireNonNull(result.getBody()).id());
        verify(facade, times(1)).createProducer(any());
    }

    @Test
    @DisplayName("Deve retornar 204 ao deletar produtor")
    void should_return_204_when_deleting_producer() {
        // Arrange
        Long id = 1L;

        when(authentication.getName()).thenReturn("user-test");

        // Act
        ResponseEntity<Void> result = controller.deleteProducer(id, authentication);

        // Assert
        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade, times(1)).deleteProducer(id, "user-test");
    }
}
