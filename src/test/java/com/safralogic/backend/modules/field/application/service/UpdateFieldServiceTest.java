package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.dto.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;

@ExtendWith(MockitoExtension.class)
class UpdateFieldServiceTest {

    @Mock
    private FieldUpdatePort updatePort;

    @Mock
    private FieldFindPort findPort;

    @Mock
    private FarmModuleFacade farmModuleFacade;

    @InjectMocks
    private UpdateFieldService service;

    @Test
    void should_updateField_when_foundAndFarmActive() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");

        Field existingField = Field.builder().id(1L).farmId(2L).identification("Gleba A").build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existingField));

        when(updatePort.update(any(Field.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Field result = service.execute(request);

        assertThat(result.getIdentification()).isEqualTo("Gleba B");
        verify(farmModuleFacade).findFarmById(2L, "user-test");
        verify(updatePort).update(existingField);
    }

    @Test
    void should_throwFieldNotFound_when_fieldDoesNotExist() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");

        when(findPort.findById(1L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(request));
        verify(farmModuleFacade, never()).findFarmById(any(), any());
        verify(updatePort, never()).update(any());
    }

    @Test
    void should_throwFarmNotFound_when_farmInactive() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("200.0"), "Milho", "Arenoso", "user-test");

        Field existingField = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(existingField));
        when(farmModuleFacade.findFarmById(2L, "user-test"))
                .thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 2L));

        assertThrows(FarmNotFoundException.class, () -> service.execute(request));
        verify(updatePort, never()).update(any());
    }
}
