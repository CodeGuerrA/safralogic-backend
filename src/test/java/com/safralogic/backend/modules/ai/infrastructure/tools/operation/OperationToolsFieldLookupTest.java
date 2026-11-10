package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.OperationByFieldNameCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.service.CreateOperationService;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** A operação agendada pelo chat cai no talhão certo, ou não grava nada. */
@ExtendWith(MockitoExtension.class)
class OperationToolsFieldLookupTest {

    @Mock
    private ToolCallEventBus toolCallEventBus;
    @Mock
    private FieldNameResolver fieldNameResolver;
    @Mock
    private CycleFindPort cycleFindPort;
    @Mock
    private CreateOperationService createOperationService;

    @InjectMocks
    private OperationTools tools;

    private static ToolContext contextOf(String userId) {
        return new ToolContext(ExtractUtils.toolContext("req-1", userId));
    }

    private static OperationByFieldNameCreationRequest request(String fieldName) {
        return new OperationByFieldNameCreationRequest(fieldName, OperationType.PLANTING, "2026-11-20", "08:00",
                new BigDecimal("10"), "Trator", "João", "Soja", "2 kg/ha", null, null, null, null);
    }

    @Test
    void ambiguousFieldName_returnsTheChoiceMessage_andSchedulesNothing() {
        when(fieldNameResolver.resolve("kc-dono", "Talhão 1"))
                .thenReturn(new FieldNameResolver.Resolution(null, "Múltiplos talhões encontrados"));

        String message = tools.createOperationByFieldName(request("Talhão 1"), contextOf("kc-dono"));

        assertThat(message).contains("Múltiplos talhões");
        verifyNoInteractions(createOperationService, cycleFindPort);
    }

    @Test
    void success_usesTheResolvedFieldAndNamesItInTheAnswer() {
        Field real = Field.builder().id(1L).farmId(3L).identification("Talhão 1").build();
        when(fieldNameResolver.resolve("kc-dono", "talhao um"))
                .thenReturn(new FieldNameResolver.Resolution(real, null));
        Cycle cycle = Cycle.builder().id(9L).build();
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.of(cycle));

        String message = tools.createOperationByFieldName(request("talhao um"), contextOf("kc-dono"));

        ArgumentCaptor<CreateOperationDomainRequest> captor = ArgumentCaptor.forClass(CreateOperationDomainRequest.class);
        verify(createOperationService).execute(captor.capture());
        assertThat(captor.getValue().fieldId()).isEqualTo(1L);
        assertThat(message).contains("Talhão 1").doesNotContain("talhao um");
        verify(toolCallEventBus, org.mockito.Mockito.atLeastOnce()).emit(any(), any());
    }
}
