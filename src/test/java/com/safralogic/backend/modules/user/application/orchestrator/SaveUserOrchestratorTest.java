package com.safralogic.backend.modules.user.application.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationResponse;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.identity.UserRollbackPort;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;
import com.safralogic.backend.modules.user.fixture.UserFixture;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * O cadastro vale o que o banco confirmou: o e-mail de boas-vindas sai depois disso e, se falhar, não desfaz
 * nem o banco nem o Keycloak (a pessoa pode pedir a recuperação de senha).
 */
class SaveUserOrchestratorTest {

    private final UserSavePort save = mock(UserSavePort.class);
    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private final UserRollbackPort rollback = mock(UserRollbackPort.class);
    private final NotificationPort notification = mock(NotificationPort.class);
    private final SaveUserOrchestrator orchestrator = new SaveUserOrchestrator(save, identity, rollback, notification);

    private final User user = UserFixture.validUser();

    @AfterEach
    void cleanSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void identityCreatesUser() {
        when(identity.createUser(any())).thenReturn(new IdentityProviderCreationResponse("kc-new", "Temp#123"));
        when(save.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void welcomeFailure_keepsTheUser_andDoesNotTouchKeycloak() {
        identityCreatesUser();
        doThrow(new IllegalStateException("fila de e-mail cheia")).when(notification)
                .sendWelcomeNotification(any(), any());

        User created = orchestrator.execute(user);

        assertThat(created.getKeycloakId()).isEqualTo("kc-new");
        verifyNoInteractions(rollback);
    }

    @Test
    void insideATransaction_welcomeOnlyGoesOutAfterCommit() {
        identityCreatesUser();
        TransactionSynchronizationManager.initSynchronization();

        orchestrator.execute(user);

        verify(notification, never()).sendWelcomeNotification(any(), any());
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(notification).sendWelcomeNotification(any(), org.mockito.ArgumentMatchers.eq("Temp#123"));
    }

    @Test
    void databaseFailure_rollsBackTheKeycloakUser_andNeverSendsTheWelcome() {
        identityCreatesUser();
        when(save.save(any())).thenThrow(new IllegalStateException("banco fora"));

        assertThatThrownBy(() -> orchestrator.execute(user)).isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> assertThat(((UserBusinessException) ex).getUserErrorCode())
                        .isEqualTo(UserErrorCode.USER_CREATION_FAILED));

        verify(rollback).performRollback("kc-new");
        verifyNoInteractions(notification);
    }

    @Test
    void businessFailure_keepsItsOwnStatusAndCode_afterRollingBack() {
        identityCreatesUser();
        when(save.save(any()))
                .thenThrow(new UserBusinessException(UserErrorCode.EMAIL_ALREADY_EXISTS, "duplicado", "x@y.com"));

        assertThatThrownBy(() -> orchestrator.execute(user)).isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> {
                    UserBusinessException business = (UserBusinessException) ex;
                    assertThat(business.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_ALREADY_EXISTS);
                    assertThat(business.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                });

        verify(rollback).performRollback("kc-new");
    }

    @Test
    void failedRollback_doesNotHideTheOriginalError() {
        identityCreatesUser();
        when(save.save(any())).thenThrow(new IllegalStateException("banco fora"));
        doThrow(new IllegalStateException("keycloak fora")).when(rollback).performRollback(any());

        // A causa não vai na exceção (a mensagem do banco pode trazer o e-mail); o erro original é o que aparece,
        // pela classe, e o da reversão não o substitui.
        assertThatThrownBy(() -> orchestrator.execute(user)).isInstanceOf(UserBusinessException.class)
                .hasMessageContaining("IllegalStateException").hasNoCause();
        verify(rollback).performRollback("kc-new");
    }

    @Test
    void failedRollback_goesWithTheDebugDetailOfTheOriginalError() {
        Logger logger = (Logger) LoggerFactory.getLogger(SaveUserOrchestrator.class);
        Level previous = logger.getLevel();
        ListAppender<ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        logger.setLevel(Level.DEBUG);
        logger.addAppender(logs);
        when(identity.createUser(any())).thenReturn(new IdentityProviderCreationResponse("kc-new", "Temp#123"));
        when(save.save(any())).thenThrow(new IllegalStateException("banco fora"));
        doThrow(new IllegalStateException("keycloak fora")).when(rollback).performRollback(any());

        try {
            assertThatThrownBy(() -> orchestrator.execute(user)).isInstanceOf(UserBusinessException.class);
        } finally {
            logger.detachAppender(logs);
            logger.setLevel(previous);
        }

        assertThat(logs.list).filteredOn(e -> e.getLevel() == Level.DEBUG && e.getThrowableProxy() != null)
                .singleElement()
                .satisfies(e -> assertThat(e.getThrowableProxy().getSuppressed())
                        .extracting(suppressed -> suppressed.getMessage()).containsExactly("keycloak fora"));
    }

    @Test
    void identityProviderFailure_neverTriesToRollBack() {
        when(identity.createUser(any())).thenThrow(new IllegalStateException("keycloak fora"));

        assertThatThrownBy(() -> orchestrator.execute(user)).isInstanceOf(UserBusinessException.class);

        verifyNoInteractions(rollback, save, notification);
    }
}
