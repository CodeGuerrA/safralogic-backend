package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrocalculator.domain.dto.LimingRequirementDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationSavePort;
import com.safralogic.backend.modules.agrocalculator.domain.service.GypsumRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.LimingRequirementCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

@ExtendWith(MockitoExtension.class)
class SaveSoilCalculationServiceTest {

    @Mock
    private FieldModuleFacade fieldModuleFacade;

    @Mock
    private CycleFindPort cycleFindPort;

    @Mock
    private SoilCalculationSavePort savePort;

    @Spy
    private final LimingRequirementCalculator limingCalculator = new LimingRequirementCalculator();

    @Spy
    private final SoilFertilityIndicesCalculator indicesCalculator = new SoilFertilityIndicesCalculator();

    @Spy
    private final GypsumRequirementCalculator gypsumCalculator = new GypsumRequirementCalculator();

    @InjectMocks
    private SaveSoilCalculationService service;

    private static LimingRequirementDomainRequest limingRequest() {
        return new LimingRequirementDomainRequest(
                new SoilSample(new BigDecimal("2.5"), new BigDecimal("1.2"), new BigDecimal("0.3"),
                        null, new BigDecimal("0.4"), new BigDecimal("6.0"), CationUnit.CMOLC_DM3),
                new BigDecimal("70"), new BigDecimal("100"), null);
    }

    @Test
    void saveLiming_fieldOfAnotherUser_lancaFieldNotFoundENaoGrava() {
        when(fieldModuleFacade.findFieldById(7L, "outro-user"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> service.saveLiming(7L, limingRequest(), "outro-user"))
                .isInstanceOf(FieldNotFoundException.class);

        verify(savePort, never()).save(any());
    }

    @Test
    void saveLiming_validRequest_gravaResultadoCalculadoNoServidor() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.of(Cycle.builder().id(3L).build()));
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        SoilCalculation saved = captor.getValue();

        assertThat(saved.getFieldId()).isEqualTo(7L);
        assertThat(saved.getCycleId()).isEqualTo(3L);
        assertThat(saved.getMethod()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION);
        assertThat(saved.getCreatedBy()).isEqualTo("user-1");
        assertThat(saved.getSource()).contains("Circular Técnica, 33");
        assertThat(saved.getInput()).containsKey("targetBaseSaturation");
        assertThat(saved.getResult().get("dosePerHectareTons").toString()).isEqualTo("3.00");
        assertThat(saved.getResult()).doesNotContainKey("method");
    }

    @Test
    void saveLiming_fieldWithoutActiveCycle_gravaComCycleIdNulo() {
        when(fieldModuleFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).build());
        when(cycleFindPort.findActiveByFieldId(7L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.saveLiming(7L, limingRequest(), "user-1");

        ArgumentCaptor<SoilCalculation> captor = ArgumentCaptor.forClass(SoilCalculation.class);
        verify(savePort).save(captor.capture());
        assertThat(captor.getValue().getCycleId()).isNull();
    }
}
