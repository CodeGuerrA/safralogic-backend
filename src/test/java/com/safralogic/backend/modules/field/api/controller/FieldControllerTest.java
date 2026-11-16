package com.safralogic.backend.modules.field.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import com.safralogic.backend.modules.field.api.dto.request.CreateFieldRequest;
import com.safralogic.backend.modules.field.api.dto.request.UpdateFieldRequest;
import com.safralogic.backend.modules.field.api.dto.response.FieldResponse;
import com.safralogic.backend.modules.field.api.mapper.FieldApiMapper;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;

@ExtendWith(MockitoExtension.class)
class FieldControllerTest {

        @Mock
        private FieldModuleFacade facade;

        @Mock
        private FieldApiMapper mapper;

        @Mock
        private Jwt jwt;

        @InjectMocks
        private FieldController controller;

        @Test
        void should_createField_andReturn201() {
                CreateFieldRequest request = new CreateFieldRequest(
                                1L, "Gleba A", new BigDecimal("100.5"), "Soja", "Argiloso");

                Field field = Field.builder().id(2L).identification("Gleba A").build();
                FieldResponse response = new FieldResponse(2L, 1L, "Gleba A", new BigDecimal("100.5"), "Soja",
                                "Argiloso", null, null, null, null);

                when(jwt.getSubject()).thenReturn("user-test");
                when(facade.createField(any(CreateFieldDomainRequest.class))).thenReturn(field);
                when(mapper.toResponse(field)).thenReturn(response);

                ResponseEntity<FieldResponse> result = controller.createField(request, jwt);

                assertEquals(HttpStatus.CREATED, result.getStatusCode());
                assertEquals(2L, java.util.Objects.requireNonNull(result.getBody()).id());
                assertEquals("Gleba A", java.util.Objects.requireNonNull(result.getBody()).identification());
        }

        @Test
        void should_findField_andReturn200() {
                Field field = Field.builder().id(1L).build();
                FieldResponse response = new FieldResponse(1L, 2L, "Gleba A", new BigDecimal("100"), null, "Arenoso",
                                null, null, null, null);

                when(jwt.getSubject()).thenReturn("user-test");
                when(facade.findFieldById(1L, "user-test")).thenReturn(field);
                when(mapper.toResponse(field)).thenReturn(response);

                ResponseEntity<FieldResponse> result = controller.findFieldById(1L, jwt);

                assertEquals(HttpStatus.OK, result.getStatusCode());
                assertEquals(1L, java.util.Objects.requireNonNull(result.getBody()).id());
        }

        @Test
        void should_listFields_andReturn200() {
                Page<Field> page = new PageImpl<>(List.of(Field.builder().id(1L).build()));
                FieldResponse response = new FieldResponse(1L, 2L, "G", BigDecimal.ONE, null, "A", null, null, null, null);

                when(jwt.getSubject()).thenReturn("user-test");
                when(facade.listFields(eq(2L), eq("user-test"), any(PageRequest.class))).thenReturn(page);
                when(mapper.toResponse(any(Field.class))).thenReturn(response);

                ResponseEntity<Page<FieldResponse>> result = controller.listFields(2L, PageRequest.of(0, 10),
                                jwt);

                assertEquals(HttpStatus.OK, result.getStatusCode());
                assertEquals(1, java.util.Objects.requireNonNull(result.getBody()).getContent().size());
        }

        @Test
        void should_updateField_andReturn200() {
                UpdateFieldRequest request = new UpdateFieldRequest("Gleba B", new BigDecimal("150"), "Milho",
                                "Arenoso");
                Field field = Field.builder().id(1L).identification("Gleba B").build();
                FieldResponse response = new FieldResponse(1L, 2L, "Gleba B", new BigDecimal("150"), "Milho", "Arenoso",
                                null, null, null, null);

                when(jwt.getSubject()).thenReturn("user-test");
                when(facade.updateField(any(UpdateFieldDomainRequest.class))).thenReturn(field);
                when(mapper.toResponse(field)).thenReturn(response);

                ResponseEntity<FieldResponse> result = controller.updateField(1L, request, jwt);

                assertEquals(HttpStatus.OK, result.getStatusCode());
                assertEquals("Gleba B", java.util.Objects.requireNonNull(result.getBody()).identification());
        }

        @Test
        void should_deleteField_andReturn204() {
                when(jwt.getSubject()).thenReturn("user-test");
                ResponseEntity<Void> result = controller.deleteField(1L, jwt);

                assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
                verify(facade).deleteField(1L, "user-test");
        }

        @Test
        void should_updateFieldLocation_passingTheRequestToTheFacade() {
                Field field = Field.builder().id(1L).build();
                FieldResponse response = new FieldResponse(1L, 2L, "G", BigDecimal.ONE, null, "A", -13.45, -56.08, null,
                                null);
                when(jwt.getSubject()).thenReturn("user-test");
                when(facade.updateFieldLocation(any())).thenReturn(field);
                when(mapper.toResponse(field)).thenReturn(response);

                controller.updateFieldLocation(1L,
                                new com.safralogic.backend.modules.field.api.dto.request.UpdateFieldLocationRequest(-13.45,
                                                -56.08),
                                jwt);

                // O que o controller promete é repassar id, ponto e dono da conta; status e corpo
                // ficam nos testes de rota (FieldLocationRoutesTest), com os serviços e tratadores reais.
                verify(facade).updateFieldLocation(
                                new com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest(
                                                1L, -13.45, -56.08, "user-test"));
        }
}
