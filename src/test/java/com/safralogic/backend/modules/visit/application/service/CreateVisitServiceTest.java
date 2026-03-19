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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticoItem;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class CreateVisitServiceTest {

    @Mock private VisitSavePort savePort;
    @Mock private FieldFindPort fieldFindPort;
    @Mock private CycleFindPort cycleFindPort;
    @Mock private FindAgriLibraryPort agriLibraryPort;
    @Mock private ObjectMapper objectMapper;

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
    void should_throw_VisitBusinessException_when_agrilibrary_item_not_found() {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        DiagnosticoItem diagRequest = new DiagnosticoItem(42L, null, null, "ALTO");
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(diagRequest), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(agriLibraryPort.findByIdAndUserId(42L, USER_ID)).thenReturn(Optional.empty());

        assertThrows(VisitBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_denormalize_nome_and_tipo_from_agrilibrary() throws Exception {
        Field field = Field.builder().id(1L).build();
        Cycle cycle = Cycle.builder().id(10L).build();
        AgriculturalLibrary agriItem = new AgriculturalLibrary();
        agriItem.setId(42L);
        agriItem.setName("Lagarta-do-cartucho");
        agriItem.setType(AgriculturalLibraryType.PEST);

        DiagnosticoItem diagRequest = new DiagnosticoItem(42L, null, null, "ALTO");
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, USER_ID, "Visita", LocalDate.now(), null, null, List.of(diagRequest), null);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));
        when(agriLibraryPort.findByIdAndUserId(42L, USER_ID)).thenReturn(Optional.of(agriItem));
        when(objectMapper.writeValueAsString(any())).thenReturn("[{\"agrilibraryId\":42,\"nome\":\"Lagarta-do-cartucho\",\"tipo\":\"PEST\",\"nivel\":\"ALTO\"}]");
        when(savePort.save(any(Visit.class))).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request);

        assertThat(result.getDiagnosticos()).contains("Lagarta-do-cartucho");
        verify(agriLibraryPort).findByIdAndUserId(42L, USER_ID);
    }
}
