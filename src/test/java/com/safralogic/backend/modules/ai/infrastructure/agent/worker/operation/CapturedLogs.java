package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import java.util.List;

import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/** O que o módulo de IA escreveu no log durante um trecho de teste. */
public final class CapturedLogs implements AutoCloseable {

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("com.safralogic.backend.modules.ai");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    public CapturedLogs() {
        appender.start();
        moduleLogger.addAppender(appender);
    }

    public List<ILoggingEvent> errors() {
        return appender.list.stream().filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR)).toList();
    }

    @Override
    public void close() {
        moduleLogger.detachAppender(appender);
    }
}
