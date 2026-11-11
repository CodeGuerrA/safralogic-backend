package com.safralogic.backend.modules.user.application.orchestrator;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

/**
 * Desativar e reativar mudam o Keycloak antes do commit. Se a transação do banco for desfeita (ouvinte do
 * UserDeletedEvent que falha, erro ao gravar, falha no commit), o Keycloak precisa voltar ao estado anterior.
 * A transação é real (gerenciador de teste dentro de um TransactionTemplate, que faz o papel do proxy do
 * {@code @Transactional}), então os callbacks de conclusão são os do Spring, não simulados à mão.
 */
class KeycloakCompensationTest {

    private static final String KC_ID = "kc-1";

    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private final UserSavePort save = mock(UserSavePort.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final DeactivateUserOrchestrator deactivate = new DeactivateUserOrchestrator(save, identity, events);
    private final ReactivateUserOrchestrator reactivate = new ReactivateUserOrchestrator(save, identity);

    private User user(boolean active) {
        return User.builder().keycloakId(KC_ID).username("ana.souza").active(active).build();
    }

    private TransactionTemplate transaction(boolean commitFails) {
        return new TransactionTemplate(new RecordingTransactionManager(commitFails));
    }

    @Test
    void deactivate_commitOk_keepsKeycloakDisabled() {
        transaction(false).executeWithoutResult(s -> deactivate.execute(user(true)));

        verify(identity).deactivateUser(KC_ID);
        verify(identity, never()).reactivateUser(any());
    }

    @Test
    void deactivate_listenerFails_reEnablesTheKeycloakUser() {
        doThrow(new IllegalStateException("ouvinte falhou")).when(events).publishEvent(any(UserDeletedEvent.class));

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(s -> deactivate.execute(user(true))))
                .isInstanceOf(IllegalStateException.class);

        verify(identity).reactivateUser(KC_ID);
    }

    @Test
    void deactivate_commitFails_reEnablesTheKeycloakUser() {
        assertThatThrownBy(() -> transaction(true).executeWithoutResult(s -> deactivate.execute(user(true))))
                .isInstanceOf(RuntimeException.class);

        verify(identity).reactivateUser(KC_ID);
    }

    @Test
    void deactivate_keycloakRefuses_hasNothingToUndo() {
        doThrow(new IllegalStateException("keycloak fora")).when(identity).deactivateUser(KC_ID);

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(s -> deactivate.execute(user(true))))
                .isInstanceOf(IllegalStateException.class);

        verify(identity, never()).reactivateUser(any());
    }

    @Test
    void reactivate_saveFails_disablesTheKeycloakUserAgain() {
        doThrow(new IllegalStateException("banco fora")).when(save).save(any());

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(s -> reactivate.execute(user(false))))
                .isInstanceOf(IllegalStateException.class);

        verify(identity).deactivateUser(KC_ID);
    }

    @Test
    void reactivate_commitOk_keepsKeycloakEnabled() {
        transaction(false).executeWithoutResult(s -> reactivate.execute(user(false)));

        verify(identity).reactivateUser(KC_ID);
        verify(identity, never()).deactivateUser(any());
    }

    @Test
    void failedCompensation_doesNotReplaceTheOriginalFailure() {
        doThrow(new IllegalStateException("ouvinte falhou")).when(events).publishEvent(any(UserDeletedEvent.class));
        doThrow(new IllegalStateException("keycloak fora")).when(identity).reactivateUser(KC_ID);

        assertThatThrownBy(() -> transaction(false).executeWithoutResult(s -> deactivate.execute(user(true))))
                .hasMessage("ouvinte falhou");
    }

    /** Gerenciador mínimo: não toca em banco, só dispara o ciclo de vida (commit, rollback, afterCompletion). */
    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager {

        private final boolean commitFails;

        private RecordingTransactionManager(boolean commitFails) {
            this.commitFails = commitFails;
        }

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            // nada a abrir
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            if (commitFails) {
                throw new IllegalStateException("commit falhou");
            }
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            // nada a desfazer
        }
    }
}
