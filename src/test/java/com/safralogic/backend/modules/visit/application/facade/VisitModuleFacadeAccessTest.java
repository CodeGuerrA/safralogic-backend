package com.safralogic.backend.modules.visit.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.application.service.CreateVisitService;
import com.safralogic.backend.modules.visit.application.service.DeleteVisitService;
import com.safralogic.backend.modules.visit.application.service.FinalizeVisitService;
import com.safralogic.backend.modules.visit.application.service.ReopenVisitService;
import com.safralogic.backend.modules.visit.application.service.GetVisitPhotoService;
import com.safralogic.backend.modules.visit.application.service.ListOwnerVisitsService;
import com.safralogic.backend.modules.visit.application.service.ListVisitsByCycleService;
import com.safralogic.backend.modules.visit.application.service.ListVisitsService;
import com.safralogic.backend.modules.visit.application.service.UpdateVisitService;
import com.safralogic.backend.modules.visit.application.service.UploadVisitPhotoService;
import com.safralogic.backend.modules.visit.application.service.VisitAccessGuard;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

/**
 * SEC-02: cada entrada do módulo de visitas confere a posse antes de agir. Outro
 * usuário recebe a recusa do guarda e nenhum serviço é chamado — em especial
 * excluir, finalizar, editar, enviar e baixar foto.
 */
@ExtendWith(MockitoExtension.class)
class VisitModuleFacadeAccessTest {

    @Mock private VisitAccessGuard guard;
    @Mock private CreateVisitService createVisitService;
    @Mock private ListVisitsByCycleService listVisitsByCycleService;
    @Mock private FinalizeVisitService finalizeVisitService;
    @Mock private ReopenVisitService reopenVisitService;
    @Mock private ListVisitsService listVisitsService;
    @Mock private ListOwnerVisitsService listOwnerVisitsService;
    @Mock private UpdateVisitService updateVisitService;
    @Mock private DeleteVisitService deleteVisitService;
    @Mock private UploadVisitPhotoService uploadVisitPhotoService;
    @Mock private GetVisitPhotoService getVisitPhotoService;

    @InjectMocks private VisitModuleFacadeImpl facade;

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    @Test
    void create_withAnotherUsersCycleId_createsNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedCycle(55L, "dono");

        assertThatThrownBy(() -> facade.createVisit(new CreateVisitDomainRequest(
                7L, "dono", "Visita", LocalDate.now(), null, null, null, null, null, 55L, null)))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(createVisitService);
    }

    @Test
    void create_inAnotherUsersField_createsNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");

        assertThatThrownBy(() -> facade.createVisit(new CreateVisitDomainRequest(
                7L, "outro", "Visita", LocalDate.now(), null, null, null, null)))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(createVisitService);
    }

    @Test
    void changes_toAnotherUsersVisit_changeNothing() {
        when(guard.requireOwned(1L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.deleteVisit(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.finalizeVisit(new FinalizeVisitDomainRequest(1L), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.updateVisit(
                new UpdateVisitDomainRequest(1L, "t", null, null, null, null, List.of()), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.uploadPhoto(1L, new byte[] { 1 }, null, "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.findById(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(deleteVisitService, finalizeVisitService, updateVisitService, uploadVisitPhotoService);
    }

    @Test
    void delete_byTheOwner_checksBeforeDeleting() {
        when(guard.requireOwned(1L, "dono")).thenReturn(Visit.builder().id(1L).fieldId(7L).build());

        facade.deleteVisit(1L, "dono");

        InOrder order = inOrder(guard, deleteVisitService);
        order.verify(guard).requireOwned(1L, "dono");
        order.verify(deleteVisitService).execute(1L);
    }

    @Test
    void ownerList_withAnotherUsersField_readsNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");

        assertThatThrownBy(() -> facade.listByOwner("outro", 7L, null, null, Pageable.unpaged()))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(listOwnerVisitsService);
    }

    @Test
    void ownerList_withoutFieldFilter_goesStraightToTheUsersScope() {
        facade.listByOwner("dono", null, null, null, Pageable.unpaged());

        verify(listOwnerVisitsService).execute("dono", null, null, null, Pageable.unpaged());
        verifyNoInteractions(guard);
    }

    @Test
    void lists_ofAnotherUser_readNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");
        doThrow(notTheOwner()).when(guard).requireOwnedCycle(5L, "outro");

        assertThatThrownBy(() -> facade.listByField(7L, Pageable.unpaged(), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.listByCycle(5L, Pageable.unpaged(), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(listVisitsService, listVisitsByCycleService);
    }

    @Test
    void photo_ofAnotherUsersVisit_isNotRead() {
        doThrow(new VisitNotFoundException(null)).when(guard).requireOwnedPhoto("fotos/x.jpg", "outro");

        assertThatThrownBy(() -> facade.getPhoto("fotos/x.jpg", "outro"))
                .isInstanceOf(VisitNotFoundException.class);
        verifyNoInteractions(getVisitPhotoService);
    }

    // ---- safra encerrada é só leitura: a posse vem antes (404), a recusa por safra depois (422) ----

    private void theVisitBelongsToACompletedCycle(VisitStatus status) {
        Visit visit = Visit.builder().id(1L).fieldId(7L).cycleId(5L).status(status).build();
        when(guard.requireOwned(1L, "dono")).thenReturn(visit);
        doThrow(ReadOnlyCycleFixture.refusal()).when(guard).requireWritableCycle(5L, "dono");
    }

    @Test
    void changes_toAVisitOfACompletedCycle_changeNothing_with422() {
        theVisitBelongsToACompletedCycle(VisitStatus.OPEN);

        assertThatThrownBy(() -> facade.deleteVisit(1L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        assertThatThrownBy(() -> facade.finalizeVisit(new FinalizeVisitDomainRequest(1L), "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        assertThatThrownBy(() -> facade.updateVisit(
                new UpdateVisitDomainRequest(1L, "t", null, null, null, null, List.of()), "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        assertThatThrownBy(() -> facade.uploadPhoto(1L, new byte[] { 1 }, null, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verifyNoInteractions(deleteVisitService, finalizeVisitService, updateVisitService, uploadVisitPhotoService);
    }

    @Test
    void reopen_ofAnotherAccountsVisit_isNotFound_andReopensNothing() {
        when(guard.requireOwned(1L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.reopenVisit(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(reopenVisitService);
    }

    @Test
    void reopen_ofAVisitOfACompletedCycle_is422_andReopensNothing() {
        theVisitBelongsToACompletedCycle(VisitStatus.FINALIZED);

        assertThatThrownBy(() -> facade.reopenVisit(1L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verifyNoInteractions(reopenVisitService);
    }

    /** Reenvio do app offline de uma finalização que já valeu: não grava nada, então segue respondendo. */
    @Test
    void finalize_ofAVisitAlreadyFinalized_inACompletedCycle_stillAnswers() {
        Visit finalized = Visit.builder().id(1L).fieldId(7L).cycleId(5L).status(VisitStatus.FINALIZED).build();
        when(guard.requireOwned(1L, "dono")).thenReturn(finalized);
        FinalizeVisitDomainRequest request = new FinalizeVisitDomainRequest(1L);
        when(finalizeVisitService.execute(request)).thenReturn(finalized);

        assertThat(facade.finalizeVisit(request, "dono")).isSameAs(finalized);
        verify(guard, org.mockito.Mockito.never()).requireWritableCycle(5L, "dono");
    }

    @Test
    void changes_toAVisitOfAnActiveCycle_goThroughAfterTheCycleCheck() {
        Visit visit = Visit.builder().id(1L).fieldId(7L).cycleId(5L).status(VisitStatus.OPEN).build();
        when(guard.requireOwned(1L, "dono")).thenReturn(visit);

        facade.deleteVisit(1L, "dono");

        InOrder order = inOrder(guard, deleteVisitService);
        order.verify(guard).requireOwned(1L, "dono");
        order.verify(guard).requireWritableCycle(5L, "dono");
        order.verify(deleteVisitService).execute(1L);
    }
}
