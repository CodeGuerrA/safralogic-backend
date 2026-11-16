package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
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

    /* A posse da foto vem da própria busca (só visitas do usuário): o guard não percorre talhão de ninguém. */
    @Test
    void requireOwnedPhoto_photoInAVisitOfTheUser_allows() {
        when(photoLookupPort.findAllWithPhoto("fotos/21-03-2026-a1.jpg", "dono"))
                .thenReturn(List.of(visitWithPhotos(7L, "fotos/21-03-2026-a1.jpg")));

        assertThatCode(() -> guard.requireOwnedPhoto("fotos/21-03-2026-a1.jpg", "dono")).doesNotThrowAnyException();
        verifyNoInteractions(fieldModuleFacade);
    }

    /* A busca por texto pode trazer candidata parecida: só a chave exata conta. */
    @Test
    void requireOwnedPhoto_similarButDifferentKey_throwsNotFound() {
        when(photoLookupPort.findAllWithPhoto("fotos/21-03-2026-1.jpg", "dono"))
                .thenReturn(List.of(visitWithPhotos(7L, "x-fotos/21-03-2026-1.jpg")));

        assertThatThrownBy(() -> guard.requireOwnedPhoto("fotos/21-03-2026-1.jpg", "dono"))
                .isInstanceOf(VisitNotFoundException.class);
    }

    /* Foto de outra conta, chave curta ou inexistente: a busca do usuário volta vazia e a resposta é a mesma. */
    @Test
    void requireOwnedPhoto_photoNotInAnyVisitOfTheUser_throwsNotFound() {
        when(photoLookupPort.findAllWithPhoto("g", "dono")).thenReturn(List.of());

        assertThatThrownBy(() -> guard.requireOwnedPhoto("g", "dono"))
                .isInstanceOf(VisitNotFoundException.class);
    }

    @Test
    void requireWritableCycle_asksTheCycleModule_withTheUser() {
        guard.requireWritableCycle(5L, "dono");

        verify(cycleModuleFacade).requireWritable(5L, "dono");
    }

    @Test
    void requireWritableCycle_ofACompletedCycle_passesTheRefusalOn() {
        doThrow(ReadOnlyCycleFixture.refusal()).when(cycleModuleFacade).requireWritable(5L, "dono");

        assertThatThrownBy(() -> guard.requireWritableCycle(5L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
    }

    @Test
    void requireWritableCycle_withoutCycle_isNotChecked() {
        guard.requireWritableCycle(null, "dono");

        verifyNoInteractions(cycleModuleFacade);
    }
}
