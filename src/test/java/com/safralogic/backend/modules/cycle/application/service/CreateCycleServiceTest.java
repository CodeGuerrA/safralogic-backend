package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.cycle.domain.service.GenerateCycleName;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;

@ExtendWith(MockitoExtension.class)
class CreateCycleServiceTest {

    @Mock
    private CycleSavePort savePort;
    @Mock
    private CycleFindPort findPort;
    @Mock
    private FieldByIdReader fieldFindPort;
    @Mock
    private GenerateCycleName generateCycleName;

    @InjectMocks
    private CreateCycleService service;

    @Test
    void should_createCycle_with_generatedName_when_fieldHasCropAndNoActiveCycle() {
        Field field = Field.builder().id(1L).currentCrop("Soja").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L);

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(generateCycleName.generate(anyString(), any(LocalDate.class))).thenReturn("Safra Soja 2025/26");
        when(savePort.save(any(Cycle.class))).thenAnswer(inv -> inv.getArgument(0));

        Cycle result = service.execute(request);

        assertThat(result.getName()).isEqualTo("Safra Soja 2025/26");
        assertThat(result.getCulture()).isEqualTo("Soja");
        assertThat(result.getStatus()).isEqualTo(CycleStatus.ACTIVE);
        verify(savePort).save(any(Cycle.class));
    }

    @Test
    void should_throw_when_fieldNotFound() {
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(99L);
        when(fieldFindPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_fieldHasNoCrop() {
        Field field = Field.builder().id(1L).currentCrop(null).build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L);
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throw_when_activeAlreadyExists() {
        Field field = Field.builder().id(1L).currentCrop("Milho").build();
        CreateCycleDomainRequest request = new CreateCycleDomainRequest(1L);
        Cycle existing = Cycle.builder().id(5L).status(CycleStatus.ACTIVE).build();

        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(field));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.of(existing));

        assertThrows(CycleBusinessException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }

    // ---- app offline: clientRequestId e startedOn (Onda 1c) ----

    private final java.util.UUID key = java.util.UUID.fromString("0b9d2c1e-6f64-4a53-8d1b-2a1f3c4d5e6f");

    @Test
    void should_returnTheExistingCycleWithoutCreating_when_theSameUserRepeatsTheKey() {
        Cycle existing = Cycle.builder().id(7L).fieldId(1L).createdBy("ana").clientRequestId(key).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).currentCrop("Soja").build()));
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.of(existing));

        Cycle result = service.execute(new CreateCycleDomainRequest(1L, "ana", key, null));

        assertThat(result).isSameAs(existing);
        verify(savePort, never()).save(any());
        verify(findPort, never()).findActiveByFieldId(any()); // o reenvio nunca cai em "já existe safra ativa"
    }

    @Test
    void should_answer409_when_theKeyBelongsToACycleOfAnotherField() {
        Cycle existing = Cycle.builder().id(7L).fieldId(99L).createdBy("ana").clientRequestId(key).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).currentCrop("Soja").build()));
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.of(existing));

        assertThrows(com.safralogic.backend.shared.sync.ClientRequestConflictException.class,
                () -> service.execute(new CreateCycleDomainRequest(1L, "ana", key, null)));
        verify(savePort, never()).save(any());
    }

    @Test
    void should_rereadTheWinner_when_aSimultaneousRequestWinsTheRace() {
        Cycle winner = Cycle.builder().id(8L).fieldId(1L).createdBy("ana").clientRequestId(key).build();
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).currentCrop("Soja").build()));
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.empty(), Optional.of(winner));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(generateCycleName.generate(anyString(), any(LocalDate.class))).thenReturn("Safra");
        when(savePort.save(any(Cycle.class)))
                .thenThrow(new com.safralogic.backend.shared.sync.DuplicateClientRequestException(null));

        assertThat(service.execute(new CreateCycleDomainRequest(1L, "ana", key, null))).isSameAs(winner);
    }

    @Test
    void should_startTheCycleOnTheDayTheFieldSent_andStoreTheOwnerAndKey() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).currentCrop("Soja").build()));
        when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.empty());
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(generateCycleName.generate(anyString(), any(LocalDate.class))).thenReturn("Safra");
        when(savePort.save(any(Cycle.class))).thenAnswer(inv -> inv.getArgument(0));
        LocalDate twoDaysAgo = LocalDate.now().minusDays(2);

        Cycle result = service.execute(new CreateCycleDomainRequest(1L, "ana", key, twoDaysAgo));

        assertThat(result.getStartDate()).isEqualTo(twoDaysAgo);
        assertThat(result.getCreatedBy()).isEqualTo("ana");
        assertThat(result.getClientRequestId()).isEqualTo(key);
        verify(generateCycleName).generate("Soja", twoDaysAgo);
    }

    @Test
    void should_refuseAStartMoreThan24hInTheFuture() {
        when(fieldFindPort.findById(1L)).thenReturn(Optional.of(Field.builder().id(1L).currentCrop("Soja").build()));
        when(findPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());

        assertThrows(com.safralogic.backend.shared.sync.ClientDateInFutureException.class,
                () -> service.execute(new CreateCycleDomainRequest(1L, "ana", null, LocalDate.now().plusDays(3))));
        verify(savePort, never()).save(any());
    }
}
