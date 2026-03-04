package com.safralogic.backend.modules.field.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.field.application.service.ListFieldService;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.UpdateFieldService;
import com.safralogic.backend.modules.field.application.service.DeleteFieldService;
import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;

@ExtendWith(MockitoExtension.class)
class FieldModuleFacadeImplTest {

    @Mock
    private CreateFieldService createService;
    @Mock
    private FindFieldService findService;
    @Mock
    private ListFieldService listService;
    @Mock
    private UpdateFieldService updateService;
    @Mock
    private DeleteFieldService deleteService;

    @InjectMocks
    private FieldModuleFacadeImpl facade;

    @Test
    void should_delegateCreate() {
        CreateFieldDomainRequest request = new CreateFieldDomainRequest(
                1L, "Gleba A", new BigDecimal("100"), null, "Argiloso");
        Field field = Field.builder().id(1L).build();
        when(createService.execute(request)).thenReturn(field);

        Field result = facade.createField(request);

        assertThat(result).isEqualTo(field);
        verify(createService).execute(request);
    }

    @Test
    void should_delegateFind() {
        Field field = Field.builder().id(1L).build();
        when(findService.execute(1L)).thenReturn(field);

        Field result = facade.findFieldById(1L);

        assertThat(result).isEqualTo(field);
        verify(findService).execute(1L);
    }

    @Test
    void should_delegateList() {
        PageRequest page = PageRequest.of(0, 10);
        Page<Field> fieldPage = new PageImpl<>(List.of(Field.builder().id(1L).build()));
        when(listService.execute(1L, page)).thenReturn(fieldPage);

        Page<Field> result = facade.listFieldsByFarm(1L, page);

        assertThat(result).isEqualTo(fieldPage);
        verify(listService).execute(1L, page);
    }

    @Test
    void should_delegateUpdate() {
        UpdateFieldDomainRequest request = new UpdateFieldDomainRequest(
                1L, "Gleba B", new BigDecimal("150"), null, "Arenoso");
        Field field = Field.builder().id(1L).build();
        when(updateService.execute(request)).thenReturn(field);

        Field result = facade.updateField(request);

        assertThat(result).isEqualTo(field);
        verify(updateService).execute(request);
    }

    @Test
    void should_delegateDelete() {
        facade.deleteField(1L);
        verify(deleteService).execute(1L);
    }
}
