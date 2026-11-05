package com.safralogic.backend.modules.visit.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import com.safralogic.backend.modules.visit.api.dto.request.CreateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

@ExtendWith(MockitoExtension.class)
class VisitControllerTest {

    @Mock
    private VisitModuleFacade facade;
    @Mock
    private VisitApiMapper mapper;
    @Mock
    private Jwt jwt;

    @InjectMocks
    private VisitController controller;

    @Test
    void should_createVisit_andReturn201() {
        CreateVisitRequest request = new CreateVisitRequest("Monitoramento", LocalDate.now(), null, null, null, null, null);
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        VisitResponse response = new VisitResponse(1L, 5L, 10L, "Monitoramento", LocalDate.now(),
                LocalTime.now(), null, null, null, null, null, List.of(), "user-id",
                VisitStatus.OPEN, null, null, null);

        when(jwt.getSubject()).thenReturn("user-id");
        when(facade.createVisit(any())).thenReturn(new CreateVisitResult(visit, true));
        when(mapper.toResponse(visit)).thenReturn(response);

        ResponseEntity<VisitResponse> result = controller.createVisit(5L, request, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().status()).isEqualTo(VisitStatus.OPEN);
    }

    @Test
    void should_return200_andNotCreateAnother_when_theClientRequestIdWasAlreadyUsed() {
        UUID clientRequestId = UUID.randomUUID();
        CreateVisitRequest request = new CreateVisitRequest("Monitoramento", LocalDate.now(), null, null, null, null,
                clientRequestId);
        Visit visit = Visit.builder().id(1L).status(VisitStatus.OPEN).build();
        VisitResponse response = new VisitResponse(1L, 5L, 10L, "Monitoramento", LocalDate.now(),
                LocalTime.now(), null, null, null, null, null, List.of(), "user-id",
                VisitStatus.OPEN, null, null, null);

        when(jwt.getSubject()).thenReturn("user-id");
        when(facade.createVisit(any())).thenReturn(new CreateVisitResult(visit, false));
        when(mapper.toResponse(visit)).thenReturn(response);

        ResponseEntity<VisitResponse> result = controller.createVisit(5L, request, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        ArgumentCaptor<CreateVisitDomainRequest> sent = ArgumentCaptor.forClass(CreateVisitDomainRequest.class);
        org.mockito.Mockito.verify(facade).createVisit(sent.capture());
        assertThat(sent.getValue().clientRequestId()).isEqualTo(clientRequestId);
        assertThat(sent.getValue().usuarioId()).isEqualTo("user-id");
    }

    @Test
    void should_finalizeVisit_andReturn200() {
        Visit visit = Visit.builder().id(1L).status(VisitStatus.FINALIZED).horaFim(LocalTime.now()).build();
        VisitResponse response = new VisitResponse(1L, 5L, 10L, "Monitoramento", LocalDate.now(),
                LocalTime.now(), LocalDate.now(), LocalTime.now(), null, null, null, List.of(), "user-id",
                VisitStatus.FINALIZED, null, null, null);

        when(facade.finalizeVisit(any(), any())).thenReturn(visit);
        when(mapper.toResponse(visit)).thenReturn(response);

        ResponseEntity<VisitResponse> result = controller.finalizeVisit(1L, null, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().status()).isEqualTo(VisitStatus.FINALIZED);
    }

    @Test
    void should_deleteVisit_andReturn204() {
        ResponseEntity<Void> result = controller.deleteVisit(1L, jwt);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }
}
