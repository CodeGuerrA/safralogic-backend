package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;

@ExtendWith(MockitoExtension.class)
class ListFieldServiceTest {

    @Mock
    private FieldListPort listPort;

    @Mock
    private FarmModuleFacade farmModuleFacade;

    @InjectMocks
    private ListFieldService service;

    @Test
    void should_listFields_when_farmActive() {
        Pageable pageable = PageRequest.of(0, 10);
        Field field = Field.builder().id(1L).farmId(2L).build();
        Page<Field> page = new PageImpl<>(List.of(field));

        when(listPort.findAllByFarmId(2L, pageable)).thenReturn(page);

        Page<Field> result = service.execute(2L, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(farmModuleFacade).findFarmById(2L);
    }

    @Test
    void should_throwFarmNotFound_when_farmInactive() {
        Pageable pageable = PageRequest.of(0, 10);
        when(farmModuleFacade.findFarmById(2L)).thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 2L));

        assertThrows(FarmNotFoundException.class, () -> service.execute(2L, pageable));
        verify(listPort, never()).findAllByFarmId(any(), any());
    }
}
