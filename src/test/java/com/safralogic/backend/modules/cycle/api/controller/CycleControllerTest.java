package com.safralogic.backend.modules.cycle.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class CycleControllerTest {

    @Mock
    private CycleModuleFacade facade;
    @Mock
    private CycleApiMapper mapper;
    @Mock
    private Jwt jwt;
    @InjectMocks
    private CycleController controller;

    @Test
    void should_createCycle_andReturn201() {
        Cycle cycle = Cycle.builder().id(1L).name("Safra Soja 2025/26").build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra Soja 2025/26", "Soja",
                LocalDate.of(2025, 10, 1), null, CycleStatus.ACTIVE, null, null, null, null, null, null);

        when(facade.createCycle(any(), any())).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.createCycle(5L, null, jwt);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertEquals("Safra Soja 2025/26", result.getBody().name());
    }

    @Test
    void should_finalizeCycle_andReturn200() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).endDate(LocalDate.now()).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra Soja 2025/26", "Soja",
                LocalDate.of(2025, 10, 1), LocalDate.now(), CycleStatus.COMPLETED, null, null, null, null, null, null);

        when(facade.completeCycle(any(), any())).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.finalizeCycle(1L, jwt);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(CycleStatus.COMPLETED, result.getBody().status());
    }

    @Test
    void should_listCycles_andReturn200() {
        List<Cycle> cycles = List.of(Cycle.builder().id(1L).build());
        CycleResponse response = new CycleResponse(1L, 5L, "Safra Soja 2025/26", "Soja",
                null, null, CycleStatus.ACTIVE, null, null, null, null, null, null);

        when(facade.listCyclesByField(eq(5L), any())).thenReturn(cycles);
        when(mapper.toResponse(any())).thenReturn(response);

        ResponseEntity<List<CycleResponse>> result = controller.listCyclesByField(5L, jwt);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(1, result.getBody().size());
    }
}
