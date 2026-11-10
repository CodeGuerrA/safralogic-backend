package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

class EmailAsyncExceptionHandlerTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(EmailAsyncExceptionHandler.class);
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attachAppender() {
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
    }

    @SuppressWarnings("unused")
    void sendWelcome(String user, String temporaryPassword) {
    }

    @Test
    void logsMethodAndFailureButNeverTheMethodArguments() throws Exception {
        Method method = getClass().getDeclaredMethod("sendWelcome", String.class, String.class);

        new EmailAsyncExceptionHandler().handleUncaughtException(
                new IllegalStateException("smtp fora do ar"), method, "ana@fazenda.com", "SenhaTemp#9876");

        String allLogs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
        assertThat(allLogs).contains("sendWelcome").contains("smtp fora do ar");
        assertThat(allLogs).doesNotContain("SenhaTemp#9876").doesNotContain("ana@fazenda.com");
    }
}
