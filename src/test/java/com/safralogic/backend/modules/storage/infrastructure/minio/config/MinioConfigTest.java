package com.safralogic.backend.modules.storage.infrastructure.minio.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;

/**
 * A subida não cai se o MinIO estiver fora (o restante do sistema segue de pé), mas a falha tem de aparecer
 * no log com o que ela causa, em vez de o primeiro upload ser a primeira notícia.
 */
class MinioConfigTest {

    @Test
    void bucketCheckFailure_isLoggedAsAnError_namingTheBucketAndTheConsequence() throws Exception {
        MinioClient client = mock(MinioClient.class);
        when(client.bucketExists(any(BucketExistsArgs.class))).thenThrow(new IllegalStateException("conexão recusada"));
        Logger logger = (Logger) LoggerFactory.getLogger(MinioConfig.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new MinioConfig(new MinioProperties("http://minio.test:9000", "key", "secret", "safralogic"))
                    .createBucketIfNotExists(client);
        } finally {
            logger.detachAppender(appender);
        }

        assertThat(appender.list).hasSize(1);
        ILoggingEvent event = appender.list.get(0);
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getFormattedMessage()).contains("safralogic").contains("upload").contains("minio.test:9000");
    }
}
