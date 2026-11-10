package com.safralogic.backend.modules.visit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;

/**
 * Editar a visita só remove ou reordena as fotos que ela já tem. Aceitar chave
 * nova pela edição deixaria "adotar" a foto de outro usuário e baixá-la como
 * se fosse da própria visita (SEC-02).
 */
@ExtendWith(MockitoExtension.class)
class VisitPhotoSyncServiceTest {

    @Mock private StorageDeletePort storageDeletePort;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private VisitPhotoSyncService service;

    @BeforeEach
    void setUp() {
        service = new VisitPhotoSyncService(storageDeletePort, objectMapper);
    }

    private Visit visitWith(String... keys) throws Exception {
        return Visit.builder().id(1L).fotos(objectMapper.writeValueAsString(List.of(keys))).build();
    }

    private List<String> photosOf(Visit visit) throws Exception {
        return List.of(objectMapper.readValue(visit.getFotos(), String[].class));
    }

    @Test
    void keyThatWasNotInTheVisit_isIgnored() throws Exception {
        Visit visit = visitWith("fotos/a.jpg");

        service.sync(visit, List.of("fotos/a.jpg", "fotos/de-outro-usuario.jpg"));

        assertThat(photosOf(visit)).containsExactly("fotos/a.jpg");
        verify(storageDeletePort, never()).delete(anyString());
    }

    @Test
    void sync_returnsTheRemovedKeys_keepsOrder_andDoesNotTouchTheStorage() throws Exception {
        Visit visit = visitWith("fotos/a.jpg", "fotos/b.jpg", "fotos/c.jpg");

        List<String> removed = service.sync(visit, List.of("fotos/c.jpg", "fotos/a.jpg"));

        assertThat(photosOf(visit)).containsExactly("fotos/c.jpg", "fotos/a.jpg");
        assertThat(removed).containsExactly("fotos/b.jpg");
        verify(storageDeletePort, never()).delete(anyString());
    }

    @Test
    void deleteFromStorage_deletesEachKey_andOneFailureDoesNotStopTheOthers() {
        org.mockito.Mockito.doThrow(new RuntimeException("storage fora")).when(storageDeletePort).delete("fotos/b.jpg");

        service.deleteFromStorage(List.of("fotos/b.jpg", "fotos/c.jpg"));

        verify(storageDeletePort).delete("fotos/b.jpg");
        verify(storageDeletePort).delete("fotos/c.jpg");
    }

    @Test
    void unreadablePhotoList_failsInsteadOfAnsweringOkWithoutRemovingAnything() {
        Visit visit = Visit.builder().id(1L).fotos("isto-nao-e-json").build();

        assertThatThrownBy(() -> service.sync(visit, List.of("fotos/a.jpg")))
                .isInstanceOfSatisfying(VisitBusinessException.class,
                        e -> assertThat(e.getVisitErrorCode()).isEqualTo(VisitErrorCode.VISIT_UPDATE_FAILED));
        assertThat(visit.getFotos()).isEqualTo("isto-nao-e-json");
    }
}
