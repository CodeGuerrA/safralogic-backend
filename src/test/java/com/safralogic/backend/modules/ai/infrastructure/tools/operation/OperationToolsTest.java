package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.OperationDetailsToolResult;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.RescheduleOperationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/**
 * SEC-04: as ferramentas de operação usam o usuário do contexto do servidor.
 * O modelo não tem parâmetro para informar (nem trocar) o dono dos dados.
 */
@ExtendWith(MockitoExtension.class)
class OperationToolsTest {

    @Mock
    private ToolCallEventBus toolCallEventBus;
    @Mock
    private OperationModuleFacade operationFacade;

    @InjectMocks
    private OperationTools tools;

    private static ToolContext contextOf(String userId) {
        return new ToolContext(ExtractUtils.toolContext("req-1", userId));
    }

    @Test
    void listScheduledOperations_usesTheUserFromTheContext() {
        OperationResponseDetails details = new OperationResponseDetails("Plantio", LocalDate.of(2026, 3, 21),
                "A1", "Fazenda Sol", "Sorriso", "MT", "Ana");
        when(operationFacade.listScheduled("kc-dono")).thenReturn(List.of(details));

        List<OperationDetailsToolResult> result = tools.listScheduledOperations(contextOf("kc-dono"));

        assertThat(result).containsExactly(OperationDetailsToolResult.from(details));
        verify(operationFacade).listScheduled("kc-dono");
    }

    @Test
    void listScheduledOperations_withoutUserInContext_doesNotCallTheService() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.listScheduledOperations(withoutUser))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(operationFacade);
    }

    @Test
    void rescheduleOperation_passesTheUserFromTheContextToTheService() {
        RescheduleOperationRequest request = new RescheduleOperationRequest(7L, "2026-10-01", "08:30");

        String message = tools.rescheduleOperation(request, contextOf("kc-dono"));

        verify(operationFacade).rescheduleOperation(7L, "kc-dono", LocalDate.of(2026, 10, 1), LocalTime.of(8, 30));
        assertThat(message).contains("sucesso");
    }

    @Test
    void rescheduleOperation_withoutUserInContext_doesNotCallTheService() {
        RescheduleOperationRequest request = new RescheduleOperationRequest(7L, "2026-10-01", "08:30");

        assertThatThrownBy(() -> tools.rescheduleOperation(request, new ToolContext(Map.of("requestId", "req-1"))))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(operationFacade);
    }
}
