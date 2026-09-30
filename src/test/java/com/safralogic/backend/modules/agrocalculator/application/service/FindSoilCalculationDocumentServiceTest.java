package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocumentAssembler;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationNotFoundException;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationListPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

/**
 * Exportação do histórico (CALC-11): o dono do talhão é conferido antes de montar o
 * documento — outro usuário recebe "não encontrado", como na exclusão.
 */
@ExtendWith(MockitoExtension.class)
class FindSoilCalculationDocumentServiceTest {

    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private SoilCalculationFindPort findPort;
    @Mock private SoilCalculationListPort listPort;

    private FindSoilCalculationDocumentService service;

    private final SoilCalculation calculation = SoilCalculation.of(7L, null, AgronomicMethod.GYPSUM_CLAY_CONTENT,
            Map.of(), Map.of(), null, "user-1").toBuilder().id(40L).build();

    @BeforeEach
    void setUp() {
        service = new FindSoilCalculationDocumentService(fieldModuleFacade, findPort, listPort,
                new SoilCalculationDocumentAssembler());
    }

    @Test
    void owner_getsTheDocument() {
        when(findPort.findById(40L)).thenReturn(Optional.of(calculation));

        assertThat(service.findDocument(40L, "user-1").id()).isEqualTo(40L);
        verify(fieldModuleFacade).findFieldById(7L, "user-1");
    }

    @Test
    void anotherUser_isRefusedAsNotFound() {
        when(findPort.findById(40L)).thenReturn(Optional.of(calculation));
        when(fieldModuleFacade.findFieldById(7L, "outro"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> service.findDocument(40L, "outro")).isInstanceOf(FieldNotFoundException.class);
    }

    @Test
    void missingCalculation_isNotFound() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findDocument(99L, "user-1"))
                .isInstanceOf(SoilCalculationNotFoundException.class);
    }

    @Test
    void fieldDocuments_checkTheFieldBeforeReading() {
        when(fieldModuleFacade.findFieldById(8L, "outro"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 8L));

        assertThatThrownBy(() -> service.listDocuments(8L, "outro")).isInstanceOf(FieldNotFoundException.class);
        verify(listPort, never()).listAllByField(any());
    }

    @Test
    void fieldDocuments_allOfThem() {
        when(listPort.listAllByField(7L)).thenReturn(List.of(calculation));

        assertThat(service.listDocuments(7L, "user-1")).extracting("id").containsExactly(40L);
    }
}
