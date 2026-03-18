package com.safralogic.backend.modules.cycle.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.cycle.api.dto.request.CreateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.request.UpdateCycleRequest;
import com.safralogic.backend.modules.cycle.api.dto.response.CycleResponse;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

@ExtendWith(MockitoExtension.class)
class CycleControllerTest {

    @Mock private CycleModuleFacade facade;
    @Mock private CycleApiMapper mapper;
    @InjectMocks private CycleController controller;

    @Test
    void should_createCycle_andReturn201() {
        CreateCycleRequest request = new CreateCycleRequest("Safra Soja 2025/26", LocalDate.of(2025, 10, 1));
        Cycle cycle = Cycle.builder().id(1L).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra Soja 2025/26", "Soja",
                LocalDate.of(2025, 10, 1), null, CycleStatus.ACTIVE, null, null);

        when(facade.createCycle(any())).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.createCycle(5L, request);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertEquals(1L, result.getBody().id());
    }

    @Test
    void should_findCycle_andReturn200() {
        Cycle cycle = Cycle.builder().id(1L).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra", "Soja", null, null, CycleStatus.ACTIVE, null, null);

        when(facade.findCycleById(1L)).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.findCycleById(1L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
    }

    @Test
    void should_listCycles_andReturn200() {
        List<Cycle> cycles = List.of(Cycle.builder().id(1L).build());
        CycleResponse response = new CycleResponse(1L, 5L, "Safra", "Soja", null, null, CycleStatus.ACTIVE, null, null);

        when(facade.listCyclesByField(5L)).thenReturn(cycles);
        when(mapper.toResponse(any())).thenReturn(response);

        ResponseEntity<List<CycleResponse>> result = controller.listCyclesByField(5L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(1, result.getBody().size());
    }

    @Test
    void should_updateCycle_andReturn200() {
        UpdateCycleRequest request = new UpdateCycleRequest(null, null, CycleStatus.COMPLETED);
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.COMPLETED).build();
        CycleResponse response = new CycleResponse(1L, 5L, "Safra", "Soja", null, LocalDate.now(), CycleStatus.COMPLETED, null, null);

        when(facade.updateCycle(any())).thenReturn(cycle);
        when(mapper.toResponse(cycle)).thenReturn(response);

        ResponseEntity<CycleResponse> result = controller.updateCycle(1L, request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(CycleStatus.COMPLETED, result.getBody().status());
    }

    @Test
    void should_deleteCycle_andReturn204() {
        doNothing().when(facade).deleteCycle(1L);

        ResponseEntity<Void> result = controller.deleteCycle(1L);

        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade).deleteCycle(1L);
    }
}
