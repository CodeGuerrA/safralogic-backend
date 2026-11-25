package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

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
import org.mockito.Spy;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.application.service.PendingActionFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.OperationByFieldNameCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.application.facade.CycleQueryFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationAssistantAccess;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** A operação agendada pelo chat cai no talhão certo, ou não grava nada. */
@ExtendWith(MockitoExtension.class)
class OperationToolsFieldLookupTest {

    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();
    @Mock
    private FieldNameResolver fieldNameResolver;
    @Mock
    private CycleQueryFacade cycleFacade;
    @Mock
    private OperationAssistantAccess operationAssistant;
    @Mock
    private OwnedFieldFinder fieldFinder;
    @Mock
    private FlowCloser flowCloser;
    private final PendingActionFixtures.Setup actions = PendingActionFixtures.setup();
    @Spy
    private com.safralogic.backend.modules.ai.application.service.PendingActionService pendingActionService = actions.service;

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
    void ambiguousFieldName_offersTheMatchesAsButtons_andProposesNothing() {
        Field a = Field.builder().id(1L).identification("Talhão 10").build();
        Field b = Field.builder().id(2L).identification("Talhão 11").build();
        when(fieldNameResolver.resolve("kc-dono", "Talhão 1"))
                .thenReturn(new FieldNameResolver.Resolution(null, "Múltiplos talhões encontrados",
                        java.util.List.of("Talhão 10", "Talhão 11")));

        String message = tools.createOperationByFieldName(request("Talhão 1"), contextOf("kc-dono"));

        assertThat(message).contains("botões").contains("Nada foi gravado");
        verify(toolCallEventBus).emitChoices("req-1", java.util.List.of(
                new com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice("Talhão 10", "Agendar a operação de Plantio no \"Talhão 10\" em 2026-11-20 às 08:00, com 10 ha, equipamento Trator, operador João, produto Soja, dosagem 2 kg/ha"),
                new com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice("Talhão 11", "Agendar a operação de Plantio no \"Talhão 11\" em 2026-11-20 às 08:00, com 10 ha, equipamento Trator, operador João, produto Soja, dosagem 2 kg/ha")));
        verify(toolCallEventBus, org.mockito.Mockito.never()).submit(any(), any());
        verifyNoInteractions(operationAssistant, cycleFacade);
    }

    @Test
    void success_proposesForTheResolvedField_andNamesItInTheAnswer() {
        Field real = Field.builder().id(1L).farmId(3L).identification("Talhão 1").build();
        when(fieldNameResolver.resolve("kc-dono", "talhao um"))
                .thenReturn(new FieldNameResolver.Resolution(real, null));
        Cycle cycle = Cycle.builder().id(9L).name("Safra").build();
        when(cycleFacade.findActiveCycle(1L, "kc-dono")).thenReturn(Optional.of(cycle));

        String message = tools.createOperationByFieldName(request("talhao um"), contextOf("kc-dono"));

        verifyNoInteractions(operationAssistant);
        var proposed = actions.store.last();
        pendingActionService.confirm(proposed.id(), "kc-dono");
        ArgumentCaptor<CreateOperationDomainRequest> captor = ArgumentCaptor.forClass(CreateOperationDomainRequest.class);
        verify(operationAssistant).createOperation(captor.capture());
        assertThat(captor.getValue().fieldId()).isEqualTo(1L);
        assertThat(message).contains("Talhão 1").doesNotContain("talhao um");
        assertThat(proposed.summaryLines()).contains("Talhão: Talhão 1");
    }
}
