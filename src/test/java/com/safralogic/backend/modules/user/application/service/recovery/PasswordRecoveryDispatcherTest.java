package com.safralogic.backend.modules.user.application.service.recovery;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.fixture.UserFixture;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryDispatcherTest {

    @Mock private PasswordRecoveryGenerationService generationService;
    @Mock private NotificationPort notificationPort;
    @InjectMocks private PasswordRecoveryDispatcher dispatcher;

    @Test
    void should_GenerateAndSendCode_when_Dispatched() {
        User user = UserFixture.validUser();
        when(generationService.generate("ana@email.com")).thenReturn("123456");

        dispatcher.dispatch(user, "ana@email.com");

        verify(notificationPort).sendRecoveryCodeNotification(user, "123456");
    }

    @Test
    void should_SwallowFailure_when_CodeGenerationFails() {
        when(generationService.generate("ana@email.com")).thenThrow(new IllegalStateException("redis fora"));

        assertThatCode(() -> dispatcher.dispatch(UserFixture.validUser(), "ana@email.com")).doesNotThrowAnyException();
    }

    @Test
    void should_SwallowFailure_when_SendFails() {
        User user = UserFixture.validUser();
        when(generationService.generate("ana@email.com")).thenReturn("123456");
        doThrow(new IllegalStateException("smtp fora")).when(notificationPort).sendRecoveryCodeNotification(user, "123456");

        assertThatCode(() -> dispatcher.dispatch(user, "ana@email.com")).doesNotThrowAnyException();
    }
}
