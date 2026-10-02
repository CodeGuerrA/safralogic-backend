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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;

/**
 * SEC-02: a visita é de quem é dono do talhão dela. A foto é pedida pela chave
 * do objeto: ela precisa estar, exatamente, na lista de uma visita do usuário.
 */
@ExtendWith(MockitoExtension.class)
class VisitAccessGuardTest {

    @Mock private FindVisitService findVisitService;
    @Mock private VisitFindPort findPort;
    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private CycleModuleFacade cycleModuleFacade;

    private VisitAccessGuard guard;

    @BeforeEach
    void setUp() {
        guard = new VisitAccessGuard(findVisitService, findPort, fieldModuleFacade, cycleModuleFacade,
                new ObjectMapper());
    }

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    private static Visit visitWithPhotos(long fieldId, String fotosJson) {
        return Visit.builder().id(1L).fieldId(fieldId).fotos(fotosJson).build();
    }

    @Test
    void visitOfTheOwnersField_isReturned() {
        Visit visit = visitWithPhotos(7L, "[]");
        when(findVisitService.execute(1L)).thenReturn(visit);

        assertThat(guard.requireOwned(1L, "dono")).isSameAs(visit);
    }

    @Test
    void visitOfAnotherUsersField_isNotFound() {
        when(findVisitService.execute(1L)).thenReturn(visitWithPhotos(7L, "[]"));
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwned(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
    }

    @Test
    void photoInAVisitOfTheUser_isAllowed() {
        when(findPort.findAllWithPhoto("fotos/21-03-2026-a1.jpg"))
                .thenReturn(List.of(visitWithPhotos(7L, "[\"fotos/21-03-2026-a1.jpg\"]")));

        assertThatCode(() -> guard.requireOwnedPhoto("fotos/21-03-2026-a1.jpg", "dono")).doesNotThrowAnyException();
    }

    /*
     * Fotos antigas guardavam a URL inteira do MinIO. A API entrega ao front a chave
     * já normalizada pelo ObjectKeyUtils.extractObjectKey, e é essa que volta no pedido.
     */
    @Test
    void legacyPhotoStoredAsFullUrl_isRecognisedByTheKeyTheApiHandsOut() {
        String handedOut = ObjectKeyUtils.extractObjectKey("http://minio:9000/safralogic/fotos/21-03-2026-1.jpg");
        when(findPort.findAllWithPhoto(handedOut)).thenReturn(List.of(
                visitWithPhotos(7L, "[\"http://minio:9000/safralogic/fotos/21-03-2026-1.jpg\"]")));

        assertThatCode(() -> guard.requireOwnedPhoto(handedOut, "dono")).doesNotThrowAnyException();
    }

    /* A busca por texto pode trazer candidata parecida: só a chave exata conta. */
    @Test
    void similarButDifferentKey_doesNotGrantAccess() {
        when(findPort.findAllWithPhoto("fotos/21-03-2026-1.jpg"))
                .thenReturn(List.of(visitWithPhotos(7L, "[\"x-fotos/21-03-2026-1.jpg\"]")));

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/21-03-2026-1.jpg", "dono"))
                .isInstanceOf(VisitNotFoundException.class);
    }

    @Test
    void photoOfAnotherUsersVisit_isNotFound() {
        when(findPort.findAllWithPhoto("fotos/21-03-2026-a1.jpg"))
                .thenReturn(List.of(visitWithPhotos(7L, "[\"fotos/21-03-2026-a1.jpg\"]")));
        when(fieldModuleFacade.findFieldById(7L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/21-03-2026-a1.jpg", "outro"))
                .isInstanceOf(VisitNotFoundException.class);
    }

    @Test
    void photoOfNoVisit_isNotFound() {
        when(findPort.findAllWithPhoto("fotos/qualquer.jpg")).thenReturn(List.of());

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/qualquer.jpg", "dono"))
                .isInstanceOf(VisitNotFoundException.class);
    }
}
