package com.safralogic.backend.modules.ai.infrastructure.agent.tools.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.OwnedCycleFinder;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.operation.application.facade.OperationsByCycleLister;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.visit.application.facade.VisitsByCycleLister;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/**
 * SEC-04: as ferramentas de relatório conferem a posse do ciclo com o usuário
 * do contexto do servidor antes de ler qualquer dado.
 */
@ExtendWith(MockitoExtension.class)
class ReportToolsTest {

    @Mock
    private FarmModuleFacade farmFacade;
    @Mock
    private OwnedFieldFinder fieldFinder;
    @Mock
    private OwnedCycleFinder cycleFinder;
    @Mock
    private OperationsByCycleLister operationsByCycle;
    @Mock
    private VisitsByCycleLister visitsByCycle;

    @InjectMocks
    private ReportTools tools;

    private static ToolContext contextOf(String userId) {
        return new ToolContext(ExtractUtils.toolContext("req-1", userId));
    }

    @Test
    void getOperationLogs_checksCycleOwnershipBeforeListing() {
        Operation operation = new Operation();
        when(operationsByCycle.listByCycle(10L, PageRequest.of(0, 50), "kc-dono"))
                .thenReturn(new PageImpl<>(List.of(operation)));

        List<Operation> result = tools.getOperationLogs(10L, contextOf("kc-dono"));

        assertThat(result).containsExactly(operation);
        InOrder order = inOrder(cycleFinder, operationsByCycle);
        order.verify(cycleFinder).findById(10L, "kc-dono");
        order.verify(operationsByCycle).listByCycle(10L, PageRequest.of(0, 50), "kc-dono");
    }

    @Test
    void getOperationLogs_ofSomeoneElsesCycle_doesNotReadTheOperations() {
        when(cycleFinder.findById(10L, "kc-dono")).thenThrow(new IllegalArgumentException("Ciclo não encontrado"));

        assertThatThrownBy(() -> tools.getOperationLogs(10L, contextOf("kc-dono")))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(operationsByCycle);
    }

    @Test
    void getOperationLogs_withoutUserInContext_doesNotTouchAnyFacade() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.getOperationLogs(10L, withoutUser))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(cycleFinder, operationsByCycle);
    }

    @Test
    void getVisitLogs_usesTheUserFromTheContext() {
        Visit visit = new Visit();
        when(visitsByCycle.listByCycle(10L, PageRequest.of(0, 50), "kc-dono"))
                .thenReturn(new PageImpl<>(List.of(visit)));

        List<Visit> result = tools.getVisitLogs(10L, contextOf("kc-dono"));

        assertThat(result).containsExactly(visit);
        verify(visitsByCycle).listByCycle(10L, PageRequest.of(0, 50), "kc-dono");
    }

    @Test
    void getVisitLogs_withoutUserInContext_doesNotCallTheFacade() {
        assertThatThrownBy(() -> tools.getVisitLogs(10L, new ToolContext(Map.of("requestId", "req-1"))))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(visitsByCycle);
    }
}
