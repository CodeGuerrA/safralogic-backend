package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

@ExtendWith(MockitoExtension.class)
class UpdateVisitServiceTest {

    @Mock
    private VisitFindPort findPort;
    @Mock
    private VisitSavePort savePort;
    @Mock
    private FindAgriLibraryPort agriLibraryPort;

    @InjectMocks
    private UpdateVisitService service;

    private final String USER_ID = "user-uuid-123";

    @Test
    void should_update_all_fields() {
        Visit visit = Visit.builder().id(1L).title("Original").diagnostico("Old").build();
        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(
                1L, "Updated", "New diag", "Atividades", "Proximas etapas", null, null);

        when(findPort.findById(1L)).thenReturn(Optional.of(visit));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Visit result = service.execute(request, USER_ID);

        assertThat(result.getTitle()).isEqualTo("Updated");
        assertThat(result.getDiagnostico()).isEqualTo("New diag");
        assertThat(result.getAtividades()).isEqualTo("Atividades");
        assertThat(result.getProximasEtapas()).isEqualTo("Proximas etapas");
        verify(savePort).save(visit);
    }

    @Test
    void should_throw_VisitNotFoundException_when_not_found() {
        when(findPort.findById(99L)).thenReturn(Optional.empty());

        UpdateVisitDomainRequest request = new UpdateVisitDomainRequest(99L, null, null, null, null, null, null);
        assertThrows(VisitNotFoundException.class, () -> service.execute(request, USER_ID));
    }
}
