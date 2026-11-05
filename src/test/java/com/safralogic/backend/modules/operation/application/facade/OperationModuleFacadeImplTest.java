package com.safralogic.backend.modules.operation.application.facade;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.operation.application.service.CreateOperationService;
import com.safralogic.backend.modules.operation.application.service.ListOperationService;
import com.safralogic.backend.modules.operation.application.service.ListOperationsByCycleService;
import com.safralogic.backend.modules.operation.application.service.OperationAccessGuard;
import com.safralogic.backend.modules.operation.application.service.UpdateOperationService;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** A posse é conferida antes do service: quem não é dono não lê nem grava nada. */
@ExtendWith(MockitoExtension.class)
class OperationModuleFacadeImplTest {

    private static final String OTHER_USER = "user-b";
    private static final Pageable PAGE = PageRequest.of(0, 10);
    private static final FieldNotFoundException NOT_OWNED =
            new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 4L);

    @Mock private OperationAccessGuard guard;
    @Mock private CreateOperationService createService;
    @Mock private ListOperationService listService;
    @Mock private ListOperationsByCycleService listOperationsByCycleService;
    @Mock private UpdateOperationService updateService;

    @InjectMocks private OperationModuleFacadeImpl facade;

    private CreateOperationDomainRequest createRequest(Long cycleId) {
        return new CreateOperationDomainRequest(4L, cycleId, OperationType.PLANTING, LocalDate.now(), LocalTime.NOON,
                BigDecimal.ONE, null, null, null, null, null, null, null, null, OTHER_USER);
    }

    @Test
    void createOperation_onSomeoneElsesTarget_savesNothing() {
        doThrow(NOT_OWNED).when(guard).requireOwnedTarget(4L, 3L, OTHER_USER);

        assertThatThrownBy(() -> facade.createOperation(createRequest(3L))).isSameAs(NOT_OWNED);

        verifyNoInteractions(createService);
    }

    @Test
    void createOperation_withoutCycleId_stillChecksTheField() {
        doThrow(NOT_OWNED).when(guard).requireOwnedTarget(4L, null, OTHER_USER);

        assertThatThrownBy(() -> facade.createOperation(createRequest(null))).isSameAs(NOT_OWNED);

        verifyNoInteractions(createService);
    }

    @Test
    void updateOperation_movingToSomeoneElsesField_savesNothing() {
        UpdateOperationDomainRequest request = mock(UpdateOperationDomainRequest.class);
        when(request.fieldId()).thenReturn(4L);
        when(request.cycleId()).thenReturn(3L);
        when(request.userId()).thenReturn(OTHER_USER);
        doThrow(NOT_OWNED).when(guard).requireOwnedTarget(4L, 3L, OTHER_USER);

        assertThatThrownBy(() -> facade.updateOperation(request)).isSameAs(NOT_OWNED);

        verifyNoInteractions(updateService);
    }

    @Test
    void listOperationsByField_ofSomeoneElsesField_readsNothing() {
        doThrow(NOT_OWNED).when(guard).requireOwnedField(4L, OTHER_USER);

        assertThatThrownBy(() -> facade.listOperationsByField(4L, OTHER_USER, PAGE)).isSameAs(NOT_OWNED);

        verifyNoInteractions(listService);
    }

    @Test
    void listOperationsByField_withoutField_listsOnlyTheUsersOwn_andNeedsNoFieldCheck() {
        when(listService.execute(null, OTHER_USER, PAGE)).thenReturn(Page.empty(PAGE));

        facade.listOperationsByField(null, OTHER_USER, PAGE);

        verify(listService).execute(null, OTHER_USER, PAGE);
        verifyNoInteractions(guard);
    }

    @Test
    void listByCycle_ofSomeoneElsesCycle_readsNothing() {
        doThrow(NOT_OWNED).when(guard).requireOwnedCycle(3L, OTHER_USER);

        assertThatThrownBy(() -> facade.listByCycle(3L, PAGE, OTHER_USER)).isSameAs(NOT_OWNED);

        verifyNoInteractions(listOperationsByCycleService);
    }

    @Test
    void listByCycle_ofOwnCycle_lists() {
        when(listOperationsByCycleService.execute(any(), any())).thenReturn(Page.empty(PAGE));

        facade.listByCycle(3L, PAGE, OTHER_USER);

        verify(guard).requireOwnedCycle(3L, OTHER_USER);
    }
}
