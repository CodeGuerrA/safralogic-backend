package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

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
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

@ExtendWith(MockitoExtension.class)
class ListFieldServiceTest {

    @Mock
    private FieldListPort listPort;

    @Mock
    private FarmFindPort farmFindPort;

    @InjectMocks
    private ListFieldService service;

    @Test
    void should_listFields_when_farmActive() {
        Pageable pageable = PageRequest.of(0, 10);
        Field field = Field.builder().id(1L).farmId(2L).build();
        PageResult<Field> page = new PageResult<>(List.of(field), 1);

        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.of(Farm.builder().id(2L).build()));
        when(listPort.findAll(2L, "user-test", new PageQuery(0, 10, List.of()))).thenReturn(page);

        Page<Field> result = service.execute(2L, "user-test", pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(farmFindPort).findById(2L, "user-test");
    }

    @Test
    void should_listFields_global_when_farmId_isNull() {
        Pageable pageable = PageRequest.of(0, 10);
        Field field = Field.builder().id(1L).farmId(2L).build();
        PageResult<Field> page = new PageResult<>(List.of(field), 1);

        // Não deve validar fazenda
        when(listPort.findAll(null, "user-test", new PageQuery(0, 10, List.of()))).thenReturn(page);

        Page<Field> result = service.execute(null, "user-test", pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(farmFindPort, never()).findById(any(), any());
    }

    @Test
    void should_listAllFields_when_unpaged() {
        // O assistente lista todos os talhões da pessoa com Pageable.unpaged(): o serviço não pode ler o número
        // da página, que nessa página sem limite lança UnsupportedOperationException.
        Field field = Field.builder().id(1L).farmId(2L).build();
        when(listPort.findAll(null, "user-test", PageQuery.unpaged(List.of())))
                .thenReturn(new PageResult<>(List.of(field), 1));

        Page<Field> result = service.execute(null, "user-test", Pageable.unpaged());

        assertThat(result.getContent()).containsExactly(field);
    }

    @Test
    void should_throwFarmNotFound_when_farmInactive() {
        Pageable pageable = PageRequest.of(0, 10);
        when(farmFindPort.findById(2L, "user-test")).thenReturn(Optional.empty());

        assertThrows(FarmNotFoundException.class, () -> service.execute(2L, "user-test", pageable));
        verify(listPort, never()).findAll(any(), any(), any());
    }
}
