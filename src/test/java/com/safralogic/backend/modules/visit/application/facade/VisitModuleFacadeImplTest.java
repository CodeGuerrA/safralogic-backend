package com.safralogic.backend.modules.visit.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.visit.application.service.*;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

@ExtendWith(MockitoExtension.class)
class VisitModuleFacadeImplTest {

    @Mock
    private CreateVisitService createVisitService;
    @Mock
    private FinalizeVisitService finalizeVisitService;
    @Mock
    private FindVisitService findVisitService;
    @Mock
    private ListVisitsService listVisitsService;
    @Mock
    private UpdateVisitService updateVisitService;
    @Mock
    private DeleteVisitService deleteVisitService;
    @Mock
    private UploadVisitPhotoService uploadVisitPhotoService;

    @Mock
    private VisitAccessGuard guard;

    @InjectMocks
    private VisitModuleFacadeImpl facade;

    @Test
    void should_delegate_createVisit_to_service() {
        CreateVisitDomainRequest request = new CreateVisitDomainRequest(
                1L, "user-id", "Visita", LocalDate.now(), null, null, null, null);
        Visit visit = Visit.builder().id(1L).build();
        when(createVisitService.execute(request)).thenReturn(new CreateVisitResult(visit, true));

        CreateVisitResult result = facade.createVisit(request);

        assertThat(result.visit().getId()).isEqualTo(1L);
        assertThat(result.created()).isTrue();
        verify(createVisitService).execute(request);
    }

    @Test
    void should_delegate_deleteVisit_to_service() {
        facade.deleteVisit(1L, "user-id");
        verify(deleteVisitService).execute(1L);
    }
}
