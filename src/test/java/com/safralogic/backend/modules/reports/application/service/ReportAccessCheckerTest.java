package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * A conferência que o pedido faz antes de responder 202: um id alheio continua sendo recusado na hora,
 * como antes da geração em segundo plano, em vez de virar um relatório falho depois.
 */
class ReportAccessCheckerTest {

    private static final String USER = "user-1";

    private final FarmModuleFacade farmFacade = mock(FarmModuleFacade.class);
    private final FarmFieldPageLister fieldFacade = mock(FarmFieldPageLister.class);
    private final CycleReader cycleFacade = mock(CycleReader.class);
    private final ReportAccessChecker checker = new ReportAccessChecker(farmFacade,
            ReportDataLoaders.of(mock(FarmReader.class), mock(FieldIdentificationReader.class),
                    mock(ProducerReader.class), fieldFacade, cycleFacade, mock(VisitPageLister.class),
                    mock(OperationPageLister.class), mock(SeasonPlanLookup.class)));

    @BeforeEach
    void ownFarmWithTwoFields() {
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).build());
        when(fieldFacade.listFields(eq(1L), eq(USER), any())).thenReturn(new PageImpl<>(List.of(
                Field.builder().id(10L).build(), Field.builder().id(11L).build())));
    }

    private GenerateReportDomainRequest request(Long cycleId, Long... fieldIds) {
        return GenerateReportDomainRequest.builder().farmId(1L).fieldIds(Arrays.asList(fieldIds)).cycleId(cycleId)
                .type(ReportType.VISIT).build();
    }

    @Test
    void ownFieldsAndOwnCycle_pass_evenWithARepeatedField() {
        when(cycleFacade.findById(5L, USER)).thenReturn(Cycle.builder().id(5L).fieldId(11L).build());

        assertThatCode(() -> checker.check(request(5L, 10L, 11L, 10L), USER)).doesNotThrowAnyException();
    }

    @Test
    void aFieldOutsideTheFarm_refusesTheWholeRequest() {
        assertThatThrownBy(() -> checker.check(request(null, 10L, 99L), USER))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aNullFieldId_isA400_notA500() {
        assertThatThrownBy(() -> checker.check(request(null, 10L, null), USER))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aiWithoutCycle_isRefusedAtRequestTime() {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(null)
                .type(ReportType.VISIT).useAi(true).build();

        assertThatThrownBy(() -> checker.check(request, USER)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aCycleOfAnotherField_isRefused() {
        when(cycleFacade.findById(6L, USER)).thenReturn(Cycle.builder().id(6L).fieldId(77L).build());

        assertThatThrownBy(() -> checker.check(request(6L, 10L), USER))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
