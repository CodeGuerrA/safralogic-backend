package com.safralogic.backend.modules.producer.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.eq;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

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

    @InjectMocks
    private ProducerController controller;

    @Test
    @DisplayName("Deve retornar 201 ao criar um produtor valido")
    void should_return_201_when_creating_valid_producer() {
        // Arrange
        CreateProducerRequest request = ProducerFixture.validCreateRequest();
        Producer producer = ProducerFixture.validProducerWithId();
        ProducerResponse response = ProducerFixture.validResponse();

        when(facade.createProducer(any())).thenReturn(producer);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<ProducerResponse> result = controller.createProducer(request);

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

        // Act
        ResponseEntity<Void> result = controller.deleteProducer(id);

        // Assert
        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade, times(1)).deleteProducer(id);
    }
}
