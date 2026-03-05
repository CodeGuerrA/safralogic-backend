package com.safralogic.backend.modules.field.application.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;

@ExtendWith(MockitoExtension.class)
class DeleteFieldServiceTest {

    @Mock
    private FieldFindPort findPort;

    @Mock
    private FieldSavePort savePort;

    @Mock
    private FarmModuleFacade farmModuleFacade;

    @InjectMocks
    private DeleteFieldService service;

    @Test
    void should_deactivateField_when_foundAndFarmActive() {
        Field field = Field.builder().id(1L).farmId(2L).active(true).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));

        service.execute(1L);

        assertFalse(field.isActive());
        verify(farmModuleFacade).findFarmById(2L);
        verify(savePort).save(field);
    }

    @Test
    void should_throwFieldNotFound_when_fieldDoesNotExist() {
        when(findPort.findById(1L)).thenReturn(Optional.empty());

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L));
        verify(farmModuleFacade, never()).findFarmById(any());
        verify(savePort, never()).save(any());
    }

    @Test
    void should_throwFarmNotFound_when_farmInactive() {
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(findPort.findById(1L)).thenReturn(Optional.of(field));
        when(farmModuleFacade.findFarmById(2L)).thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 2L));

        assertThrows(FarmNotFoundException.class, () -> service.execute(1L));
        verify(savePort, never()).save(any());
    }
}
