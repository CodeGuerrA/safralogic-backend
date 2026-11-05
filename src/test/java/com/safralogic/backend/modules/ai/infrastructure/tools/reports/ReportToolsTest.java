package com.safralogic.backend.modules.ai.infrastructure.tools.reports;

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

import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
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
    private FieldModuleFacade fieldFacade;
    @Mock
    private CycleModuleFacade cycleFacade;
    @Mock
    private OperationModuleFacade operationFacade;
    @Mock
    private VisitModuleFacade visitFacade;

    @InjectMocks
    private ReportTools tools;

    private static ToolContext contextOf(String userId) {
        return new ToolContext(ExtractUtils.toolContext("req-1", userId));
    }

    @Test
    void getOperationLogs_checksCycleOwnershipBeforeListing() {
        Operation operation = new Operation();
        when(operationFacade.listByCycle(10L, PageRequest.of(0, 50), "kc-dono"))
                .thenReturn(new PageImpl<>(List.of(operation)));

        List<Operation> result = tools.getOperationLogs(10L, contextOf("kc-dono"));

        assertThat(result).containsExactly(operation);
        InOrder order = inOrder(cycleFacade, operationFacade);
        order.verify(cycleFacade).findById(10L, "kc-dono");
        order.verify(operationFacade).listByCycle(10L, PageRequest.of(0, 50), "kc-dono");
    }

    @Test
    void getOperationLogs_ofSomeoneElsesCycle_doesNotReadTheOperations() {
        when(cycleFacade.findById(10L, "kc-dono")).thenThrow(new IllegalArgumentException("Ciclo não encontrado"));

        assertThatThrownBy(() -> tools.getOperationLogs(10L, contextOf("kc-dono")))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(operationFacade);
    }

    @Test
    void getOperationLogs_withoutUserInContext_doesNotTouchAnyFacade() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.getOperationLogs(10L, withoutUser))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(cycleFacade, operationFacade);
    }

    @Test
    void getVisitLogs_usesTheUserFromTheContext() {
        Visit visit = new Visit();
        when(visitFacade.listByCycle(10L, PageRequest.of(0, 50), "kc-dono"))
                .thenReturn(new PageImpl<>(List.of(visit)));

        List<Visit> result = tools.getVisitLogs(10L, contextOf("kc-dono"));

        assertThat(result).containsExactly(visit);
        verify(visitFacade).listByCycle(10L, PageRequest.of(0, 50), "kc-dono");
    }

    @Test
    void getVisitLogs_withoutUserInContext_doesNotCallTheFacade() {
        assertThatThrownBy(() -> tools.getVisitLogs(10L, new ToolContext(Map.of("requestId", "req-1"))))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(visitFacade);
    }
}
