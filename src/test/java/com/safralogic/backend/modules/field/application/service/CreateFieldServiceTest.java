package com.safralogic.backend.modules.field.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

@ExtendWith(MockitoExtension.class)
class CreateFieldServiceTest {

    @Mock
    private FieldSavePort savePort;

    @Mock
    private FarmModuleFacade farmModuleFacade;

    @InjectMocks
    private CreateFieldService service;

    @Test
    void should_createField_when_farmIsActive() {
        // Arrange
        CreateFieldDomainRequest request = new CreateFieldDomainRequest(
                1L, "Gleba A", new BigDecimal("100.0"), "Soja", "Argiloso", "user-test");

        when(farmModuleFacade.findFarmById(anyLong(), anyString()))
                .thenReturn(Farm.builder().id(1L).active(true).build());

        Field savedField = Field.builder()
                .id(1L)
                .farmId(1L)
                .identification("Gleba A")
                .area(new BigDecimal("100.0"))
                .active(true)
                .build();

        when(savePort.save(any(Field.class))).thenReturn(savedField);

        // Act
        Field result = service.execute(request);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.isActive()).isTrue();
        verify(farmModuleFacade).findFarmById(1L, "user-test");
        verify(savePort).save(any(Field.class));
    }

    @Test
    void should_throwException_when_farmNotFound() {
        // Arrange
        CreateFieldDomainRequest request = new CreateFieldDomainRequest(
                1L, "Gleba A", new BigDecimal("100.0"), "Soja", "Argiloso", "user-test");

        when(farmModuleFacade.findFarmById(1L, "user-test"))
                .thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 1L));

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> service.execute(request));
        verify(savePort, never()).save(any());
    }
}
