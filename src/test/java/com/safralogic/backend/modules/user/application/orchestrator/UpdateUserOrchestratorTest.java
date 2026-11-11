package com.safralogic.backend.modules.user.application.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.user.UserEmailUpdateService;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.application.validator.EmailUpdateValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.fixture.UserFixture;

/**
 * A troca de e-mail grava o mesmo e-mail normalizado do cadastro (minúsculas, sem espaços) no provedor de
 * identidade e no banco, e desfaz o provedor se o banco falhar por qualquer motivo.
 */
class UpdateUserOrchestratorTest {

    private final UserFinderService finder = mock(UserFinderService.class);
    private final EmailUpdateValidator validator = mock(EmailUpdateValidator.class);
    private final UserEmailUpdateService update = mock(UserEmailUpdateService.class);
    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private final UpdateUserOrchestrator orchestrator = new UpdateUserOrchestrator(finder, validator, update, identity);

    private final User current = UserFixture.validUser();

    @Test
    void emailIsNormalizedBeforeReachingTheIdentityProviderAndTheDatabase() {
        when(finder.findById("u1")).thenReturn(current);
        User updated = User.builder().keycloakId(current.getKeycloakId()).email("ana@fazenda.com").build();
        when(update.updateEmail("u1", "ana@fazenda.com")).thenReturn(updated);

        User result = orchestrator.execute("u1", "  Ana@Fazenda.COM ");

        assertThat(result.getEmail()).isEqualTo("ana@fazenda.com");
        InOrder order = inOrder(identity, update);
        order.verify(identity).updateUser(current.getKeycloakId(), "ana@fazenda.com");
        order.verify(update).updateEmail("u1", "ana@fazenda.com");
    }

    @Test
    void anyDatabaseFailure_putsTheOldEmailBackInTheIdentityProvider() {
        when(finder.findById("u1")).thenReturn(current);
        when(update.updateEmail("u1", "ana@fazenda.com")).thenThrow(new IllegalStateException("commit falhou"));

        assertThatThrownBy(() -> orchestrator.execute("u1", "Ana@Fazenda.com"))
                .isInstanceOf(IllegalStateException.class);

        verify(identity).updateUser(current.getKeycloakId(), current.getEmail());
    }

    @Test
    void invalidEmail_isRefusedBeforeTouchingTheIdentityProviderOrTheDatabase() {
        when(finder.findById("u1")).thenReturn(current);
        doThrow(new UserBusinessException(UserErrorCode.EMAIL_ALREADY_EXISTS, "duplicado", "ana@fazenda.com"))
                .when(validator).validate(current, "ana@fazenda.com");

        assertThatThrownBy(() -> orchestrator.execute("u1", "Ana@Fazenda.com"))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_ALREADY_EXISTS));

        verifyNoInteractions(identity, update);
    }

    @Test
    void identityProviderFailure_leavesTheDatabaseAlone_andDoesNotTryToCompensate() {
        when(finder.findById("u1")).thenReturn(current);
        doThrow(new IllegalStateException("keycloak fora")).when(identity)
                .updateUser(current.getKeycloakId(), "ana@fazenda.com");

        assertThatThrownBy(() -> orchestrator.execute("u1", "Ana@Fazenda.com"))
                .isInstanceOf(IllegalStateException.class).hasMessage("keycloak fora");

        verifyNoInteractions(update);
        verify(identity, times(1)).updateUser(any(), any());
    }

    @Test
    void failedCompensation_doesNotHideTheDatabaseError() {
        when(finder.findById("u1")).thenReturn(current);
        when(update.updateEmail("u1", "ana@fazenda.com")).thenThrow(new IllegalStateException("commit falhou"));
        doNothing().doThrow(new IllegalStateException("keycloak fora")).when(identity)
                .updateUser(any(), any());

        assertThatThrownBy(() -> orchestrator.execute("u1", "Ana@Fazenda.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("commit falhou")
                .satisfies(e -> assertThat(e.getSuppressed()).extracting(Throwable::getMessage)
                        .containsExactly("keycloak fora"));
    }
}
