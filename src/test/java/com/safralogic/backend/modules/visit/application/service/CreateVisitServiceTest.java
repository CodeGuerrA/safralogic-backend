package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class CreateVisitServiceTest {

    @Mock
    private VisitSavePort savePort;
    @Mock
    private FieldFindPort fieldFindPort;
    @Mock
    private CycleFindPort cycleFindPort;

    @InjectMocks
    private CreateVisitService service;

    private final String USER_ID = "user-uuid-123";

    @Test
    void should_createVisit_with_OPEN_status_and_horaInicio_when_fieldAndCycleExist() throws Exception {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Monitoramento V4", LocalDate.now(),
                "Diagnóstico geral", "Avaliação feita", List.of(), "Reavaliar em 7 dias");

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request);

        assertThat(result.getStatus()).isEqualTo(VisitStatus.OPEN);
        assertThat(result.getCycleId()).isEqualTo(10L);
        assertThat(result.getHoraInicio()).isNotNull();
        assertThat(result.isActive()).isTrue();
        verify(savePort).save(any(Visit.class));
    }

    @Test
    void should_throw_FieldNotFoundException_when_field_not_found() {
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                99L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(), null);

        when(fieldFindPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_VisitBusinessException_VISIT_NO_ACTIVE_CYCLE_when_no_active_cycle() {
        Field field = Field.builder().id(1L).build();
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());

        assertThrows(VisitBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_create_visit_with_diagnostico_items() {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();

        DiagnosticoItem diagRequest = new DiagnosticoItem(42L, "Lagarta-do-Cartucho", "PEST", SeverityLevel.SEVERO);
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(diagRequest), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request);

        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getItems().get(0).getAgrilibraryId()).isEqualTo(42L);
        assertThat(result.getItems().get(0).getNome()).isEqualTo("Lagarta-do-Cartucho");
        assertThat(result.getItems().get(0).getTipo()).isEqualTo("PEST");
        assertThat(result.getItems().get(0).getNivel()).isEqualTo(SeverityLevel.SEVERO);
    }
}
