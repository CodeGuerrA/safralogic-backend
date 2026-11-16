package com.safralogic.backend.modules.cycle.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

/**
 * SEC-02: o ciclo não guarda dono — é de quem é dono do talhão dele, pela mesma
 * regra do FieldModuleFacade. Outro usuário recebe "não encontrado".
 */
@ExtendWith(MockitoExtension.class)
class CycleAccessGuardTest {

    @Mock private FindCycleByIdService findCycleByIdService;
    @Mock private FieldModuleFacade fieldModuleFacade;

    @InjectMocks private CycleAccessGuard guard;

    @Test
    void cycleOfTheOwnersField_isReturned() {
        Cycle cycle = Cycle.builder().id(5L).fieldId(7L).build();
        when(findCycleByIdService.execute(5L)).thenReturn(cycle);

        assertThat(guard.requireOwned(5L, "dono")).isSameAs(cycle);
        verify(fieldModuleFacade).findFieldById(7L, "dono");
    }

    @Test
    void cycleOfAnotherUsersField_isNotFound() {
        when(findCycleByIdService.execute(5L)).thenReturn(Cycle.builder().id(5L).fieldId(7L).build());
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> guard.requireOwned(5L, "outro")).isInstanceOf(CycleNotFoundException.class);
    }

    /**
     * L1 da revisão de 16/11/2026: "é de outro dono" e "não existe" têm de ser indistinguíveis (mesma exceção,
     * mesma chave de mensagem, mesmo status e mesmo texto), senão a resposta diz quais ids existem.
     * Fonte: security-fundamentals.md item 1 e OWASP API1:2023 (BOLA).
     */
    @Test
    void cycleOfAnotherUser_andUnknownCycle_areIndistinguishable() {
        when(findCycleByIdService.execute(5L)).thenReturn(Cycle.builder().id(5L).fieldId(7L).build());
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));
        when(findCycleByIdService.execute(5L + 1)).thenThrow(new CycleNotFoundException(
                CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado: id=6", 6L));

        CycleNotFoundException otherOwner = catchThrowableOfType(CycleNotFoundException.class,
                () -> guard.requireOwnedWithField(5L, "outro"));
        CycleNotFoundException unknown = catchThrowableOfType(CycleNotFoundException.class,
                () -> guard.requireOwnedWithField(6L, "outro"));

        assertThat(otherOwner.getErrorCode()).isEqualTo("cycle.not-found").isEqualTo(unknown.getErrorCode());
        assertThat(otherOwner.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND).isEqualTo(unknown.getHttpStatus());
        assertThat(otherOwner.getMessage()).isEqualTo("Ciclo não encontrado: id=5");
        assertThat(otherOwner.getCause()).isNull(); // a causa (talhão) não pode vazar nem em log de resposta
    }

    @Test
    void fieldOfAnotherUser_stillAnswersFieldNotFound_whenTheCallerAsksForTheField() {
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> guard.requireOwnedField(7L, "outro")).isInstanceOf(FieldNotFoundException.class);
    }

    @Test
    void unknownCycle_isNotFoundBeforeLookingAtTheField() {
        when(findCycleByIdService.execute(99L)).thenThrow(
                new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND, "Ciclo não encontrado", 99L));

        assertThatThrownBy(() -> guard.requireOwned(99L, "dono")).isInstanceOf(CycleNotFoundException.class);
        verify(fieldModuleFacade, never()).findFieldById(anyLong(), anyString());
    }

    /**
     * Safra encerrada é só leitura: a recusa é 422, o mesmo status de OPERATION_CYCLE_COMPLETED, para o mesmo caso
     * responder igual no sistema todo. Fonte: CreateOperationService (molde) e testing-strategy.md.
     */
    @Test
    void completedCycle_isRefusedAsReadOnly_with422() {
        Cycle completed = Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build();

        assertThatThrownBy(() -> guard.requireWritable(completed))
                .isInstanceOfSatisfying(CycleBusinessException.class, e -> {
                    assertThat(e.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_READ_ONLY);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });
    }

    @Test
    void activeCycle_isWritable() {
        Cycle active = Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.ACTIVE).build();

        assertThat(guard.requireWritable(active)).isSameAs(active);
    }

    @Test
    void ownedWritable_checksTheOwnerBeforeTheStatus_soAnotherUsersCompletedCycleIs404() {
        when(findCycleByIdService.execute(5L))
                .thenReturn(Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build());
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThatThrownBy(() -> guard.requireOwnedWritable(5L, "outro"))
                .isInstanceOf(CycleNotFoundException.class);
    }

    @Test
    void ownedWritable_ofTheOwnersCompletedCycle_is422() {
        when(findCycleByIdService.execute(5L))
                .thenReturn(Cycle.builder().id(5L).fieldId(7L).status(CycleStatus.COMPLETED).build());

        assertThatThrownBy(() -> guard.requireOwnedWritable(5L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class,
                        e -> assertThat(e.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_READ_ONLY));
    }
}
