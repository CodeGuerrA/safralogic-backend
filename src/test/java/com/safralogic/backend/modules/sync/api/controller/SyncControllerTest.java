package com.safralogic.backend.modules.sync.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

import com.safralogic.backend.modules.sync.api.dto.response.SyncChangesResponse;
import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.application.facade.SyncModuleFacade;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;

@ExtendWith(MockitoExtension.class)
class SyncControllerTest {

    @Mock private SyncModuleFacade facade;
    @Mock private Jwt jwt;
    @InjectMocks private SyncController controller;

    @Test
    void theOwnerComesFromTheTokenAndTheShapeIsTheContractTheAppExpects() {
        when(jwt.getSubject()).thenReturn("ana-sub");
        when(facade.changes(SyncEntity.SOIL_ANALYSIS_LAYER, "ana-sub", "abc", 50))
                .thenReturn(new SyncChanges(List.of("x"), Map.of(3L, "\"9\""), List.of(7L), "next", true));

        SyncChangesResponse response = controller.changes("soil-analysis-layers", "abc", "50", jwt);

        assertThat(response.items()).containsExactly("x");
        assertThat(response.etags()).containsEntry(3L, "\"9\"");
        assertThat(response.deletedIds()).containsExactly(7L);
        assertThat(response.nextCursor()).isEqualTo("next");
        assertThat(response.hasMore()).isTrue();
    }

    @Test
    void withoutCursorAndLimitTheFacadeGetsNulls() {
        when(jwt.getSubject()).thenReturn("ana-sub");
        when(facade.changes(SyncEntity.LIBRARY, "ana-sub", null, null))
                .thenReturn(new SyncChanges(List.of(), Map.of(), List.of(), "n", false));

        controller.changes("library", null, null, jwt);

        verify(facade).changes(SyncEntity.LIBRARY, "ana-sub", null, null);
    }

    @Test
    void anUnknownEntityIs404AndNeverReachesTheFacade() {
        for (String bad : new String[] { "users", "../etc", "OPERATIONS", "operations ", "" }) {
            assertThatThrownBy(() -> controller.changes(bad, null, null, jwt)).isInstanceOfSatisfying(
                    SyncBusinessException.class, e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        }
        verifyNoInteractions(facade);
    }

    @Test
    void aNonNumericLimitIs400() {
        assertThatThrownBy(() -> controller.changes("operations", null, "dez", jwt)).isInstanceOfSatisfying(
                SyncBusinessException.class, e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
