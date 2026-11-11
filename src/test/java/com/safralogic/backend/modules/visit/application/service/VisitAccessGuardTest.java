package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitPhotoLookupPort;

/**
 * SEC-02: a visita é de quem é dono do talhão dela. A foto é pedida pela chave
 * do objeto: ela precisa estar, exatamente, na lista de uma visita do usuário.
 */
@ExtendWith(MockitoExtension.class)
class VisitAccessGuardTest {

    @Mock private FindVisitService findVisitService;
    @Mock private VisitPhotoLookupPort photoLookupPort;
    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private CycleModuleFacade cycleModuleFacade;

    private VisitAccessGuard guard;

    @BeforeEach
    void setUp() {
        guard = new VisitAccessGuard(findVisitService, photoLookupPort, fieldModuleFacade, cycleModuleFacade);
    }

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    private static Visit visitWithPhotos(long fieldId, String... photoKeys) {
        return Visit.builder().id(1L).fieldId(fieldId).photos(List.of(photoKeys)).build();
    }

    @Test
    void requireOwned_visitOfTheOwnersField_returnsTheVisit() {
        Visit visit = visitWithPhotos(7L);
        when(findVisitService.execute(1L)).thenReturn(visit);

        assertThat(guard.requireOwned(1L, "dono")).isSameAs(visit);
    }

    @Test
    void requireOwned_visitOfAnotherUsersField_throwsNotFound() {
        when(findVisitService.execute(1L)).thenReturn(visitWithPhotos(7L));
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwned(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
    }

    @Test
    void requireOwnedPhoto_photoInAVisitOfTheUser_allows() {
        when(photoLookupPort.findAllWithPhoto("fotos/21-03-2026-a1.jpg"))
                .thenReturn(List.of(visitWithPhotos(7L, "fotos/21-03-2026-a1.jpg")));

        assertThatCode(() -> guard.requireOwnedPhoto("fotos/21-03-2026-a1.jpg", "dono")).doesNotThrowAnyException();
    }

    /* A busca por texto pode trazer candidata parecida: só a chave exata conta. */
    @Test
    void requireOwnedPhoto_similarButDifferentKey_throwsNotFound() {
        when(photoLookupPort.findAllWithPhoto("fotos/21-03-2026-1.jpg"))
                .thenReturn(List.of(visitWithPhotos(7L, "x-fotos/21-03-2026-1.jpg")));

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/21-03-2026-1.jpg", "dono"))
                .isInstanceOf(VisitNotFoundException.class);
    }

    @Test
    void requireOwnedPhoto_photoOfAnotherUsersVisit_throwsNotFound() {
        when(photoLookupPort.findAllWithPhoto("fotos/21-03-2026-a1.jpg"))
                .thenReturn(List.of(visitWithPhotos(7L, "fotos/21-03-2026-a1.jpg")));
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/21-03-2026-a1.jpg", "outro"))
                .isInstanceOf(VisitNotFoundException.class);
    }

    @Test
    void requireOwnedPhoto_photoOfNoVisit_throwsNotFound() {
        when(photoLookupPort.findAllWithPhoto("fotos/qualquer.jpg")).thenReturn(List.of());

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/qualquer.jpg", "dono"))
                .isInstanceOf(VisitNotFoundException.class);
    }
}
