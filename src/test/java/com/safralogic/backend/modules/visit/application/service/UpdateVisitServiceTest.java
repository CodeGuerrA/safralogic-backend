package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class UpdateVisitServiceTest {

    @Mock private VisitLockPort lockPort;
    @Mock private VisitSavePort savePort;
    @Mock private VisitDiagnosticItemsResolver diagnosticItemsResolver;
    @Mock private VisitPhotoSyncService photoSyncService;

    @InjectMocks
    private UpdateVisitService service;

    private final String userId = "user-uuid-123";

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void should_update_all_fields() {
        Visit visit = Visit.builder().id(1L).title("Original").diagnosis("Old").build();
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "Updated", "New diag", "Atividades", "Proximas etapas", null, null);

        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request, userId);

        assertThat(result.getTitle()).isEqualTo("Updated");
        assertThat(result.getDiagnosis()).isEqualTo("New diag");
        assertThat(result.getActivities()).isEqualTo("Atividades");
        assertThat(result.getNextSteps()).isEqualTo("Proximas etapas");
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(lockPort.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(99L, null, null, null, null, null, null);
        assertThrows(VisitNotFoundException.class, () -> service.execute(request, userId));
    }

    @Test
    void should_delegate_photo_sync_when_photos_present() {
        Visit visit = Visit.builder().id(1L).title("V1")
                .photos(List.of("photo-a.jpg", "photo-b.jpg")).build();
        List<String> remainingKeys = List.of("photo-a.jpg");
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "V1", "diag", "ativ", "prox", null, remainingKeys);

        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute(request, userId);

        verify(photoSyncService).sync(visit, remainingKeys);
    }

    @Test
    void should_not_delete_photos_from_storage_when_saving_the_visit_fails() {
        Visit visit = Visit.builder().id(1L).title("V1").photos(List.of("photo-a.jpg", "photo-b.jpg")).build();
        List<String> remainingKeys = List.of("photo-a.jpg");
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "V1", "diag", "ativ", "prox", null, remainingKeys);
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(photoSyncService.sync(visit, remainingKeys)).thenReturn(List.of("photo-b.jpg"));
        when(savePort.save(any())).thenThrow(new IllegalStateException("412 If-Match"));

        assertThrows(IllegalStateException.class, () -> service.execute(request, userId));

        verify(photoSyncService, never()).deleteFromStorage(any());
    }

    @Test
    void should_delete_removed_photos_from_storage_only_after_saving_the_visit() {
        Visit visit = Visit.builder().id(1L).title("V1").photos(List.of("photo-a.jpg", "photo-b.jpg")).build();
        List<String> remainingKeys = List.of("photo-a.jpg");
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "V1", "diag", "ativ", "prox", null, remainingKeys);
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(photoSyncService.sync(visit, remainingKeys)).thenReturn(List.of("photo-b.jpg"));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute(request, userId);

        InOrder order = inOrder(savePort, photoSyncService);
        order.verify(savePort).save(visit);
        order.verify(photoSyncService).deleteFromStorage(List.of("photo-b.jpg"));
    }

    @Test
    void should_wait_for_the_commit_before_deleting_removed_photos_from_storage() {
        TransactionSynchronizationManager.initSynchronization();
        updateRemovingPhotoB();

        verify(photoSyncService, never()).deleteFromStorage(any());

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(photoSyncService).deleteFromStorage(List.of("photo-b.jpg"));
    }

    @Test
    void should_keep_removed_photos_in_storage_when_the_transaction_rolls_back() {
        TransactionSynchronizationManager.initSynchronization();
        updateRemovingPhotoB();

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(photoSyncService, never()).deleteFromStorage(any());
    }

    private void updateRemovingPhotoB() {
        Visit visit = Visit.builder().id(1L).title("V1").photos(List.of("photo-a.jpg", "photo-b.jpg")).build();
        List<String> remainingKeys = List.of("photo-a.jpg");
        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(photoSyncService.sync(visit, remainingKeys)).thenReturn(List.of("photo-b.jpg"));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute(new UpdateVisitDomainRequest(1L, "V1", "diag", "ativ", "prox", null, remainingKeys), userId);
    }

    @Test
    void should_not_call_photo_sync_when_photos_is_null() {
        Visit visit = Visit.builder().id(1L).title("V1")
                .photos(List.of("photo-a.jpg")).build();
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "V1", "diag", "ativ", "prox", null, null);

        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute(request, userId);

        verify(photoSyncService, never()).sync(any(), any());
    }

    @Test
    void should_throw_VisitBusinessException_when_visit_is_finalized() {
        Visit visit = Visit.builder().id(1L).title("V1").build();
        visit.finish(java.time.LocalDateTime.of(2026, 11, 20, 10, 0), null);

        when(lockPort.findByIdForUpdate(1L)).thenReturn(Optional.of(visit));

        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "Updated", "diag", "ativ", "prox", null, null);

        assertThrows(VisitBusinessException.class, () -> service.execute(request, userId));
        verify(savePort, never()).save(any());
    }

    /* Sem transação aberta o VisitLockPort recusa a chamada (MANDATORY): a trava só vale se a leitura e a gravação dividem a transação. */
    @Test
    void should_run_inside_one_transaction_so_the_row_lock_covers_the_save() {
        assertThat(UpdateVisitService.class.isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class))
                .as("UpdateVisitService precisa de @Transactional").isTrue();
    }
}
