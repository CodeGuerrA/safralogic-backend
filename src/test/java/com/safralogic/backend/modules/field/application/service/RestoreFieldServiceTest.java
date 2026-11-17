package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.field.domain.port.FieldRestorePort;

class RestoreFieldServiceTest {

    private final FieldByIdReader fields = mock(FieldByIdReader.class);
    private final FarmFindPort farms = mock(FarmFindPort.class);
    private final FieldRestorePort restore = mock(FieldRestorePort.class);
    private final RestoreFieldService service = new RestoreFieldService(fields, farms, restore);

    private Field activeField() {
        Field field = mock(Field.class);
        when(field.getFarmId()).thenReturn(5L);
        when(fields.findById(9L)).thenReturn(Optional.of(field));
        return field;
    }

    /** Talhão ativo de outra conta responde igual a id inexistente: o id não vaza. */
    @Test
    void activeFieldOfAnotherAccount_looksLikeAnUnknownId() {
        activeField();
        when(farms.findById(5L, "outro")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(9L, "outro")).isInstanceOf(FieldNotFoundException.class);
        verifyNoInteractions(restore);
    }

    @Test
    void activeFieldOfTheOwner_isReturnedAsIs() {
        Field field = activeField();
        when(farms.findById(5L, "dono")).thenReturn(Optional.of(mock(Farm.class)));

        assertThat(service.execute(9L, "dono")).isSameAs(field);
        verifyNoInteractions(restore);
    }

    @Test
    void unknownOrForeignDeletedField_isNotFound() {
        when(fields.findById(9L)).thenReturn(Optional.empty());
        when(restore.restore(9L, "outro")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(9L, "outro")).isInstanceOf(FieldNotFoundException.class);
        verify(restore).restore(9L, "outro");
    }
}
