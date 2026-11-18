package com.safralogic.backend.modules.reports.infrastructure.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.application.service.ReportAccessChecker;
import com.safralogic.backend.modules.reports.application.service.ReportGenerationJob;
import com.safralogic.backend.modules.reports.application.service.RequestReportService;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.domain.port.ReportInProgressPort;
import com.safralogic.backend.modules.reports.domain.port.ReportReplayPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.reports.infrastructure.config.ReportAsyncConfig;

/**
 * RNF07 com as peças reais do Spring (evento, ouvinte, @Async e o pool reportTaskExecutor): o pedido volta
 * enquanto a montagem ainda está presa, a montagem roda no pool próprio e, com a fila cheia, o pedido falha
 * na hora em vez de ficar "gerando" para sempre. Só o banco e a montagem são dublês.
 *
 * <p>Um contexto, e portanto um pool, por teste: o @AfterEach solta as montagens presas, mas as threads ainda
 * terminam quando o teste seguinte começa. No pool dividido, o teste da fila cheia contava com 4 threads livres
 * e recusava antes do 55º pedido (passava sozinho e falhava na suíte inteira).
 */
@SpringJUnitConfig({ RequestReportService.class, ReportGenerationListener.class, ReportAsyncConfig.class,
        ReportRequestIsAsynchronousTest.AsyncOn.class })
@DirtiesContext(classMode = ClassMode.AFTER_EACH_TEST_METHOD)
class ReportRequestIsAsynchronousTest {

    @Configuration
    @EnableAsync
    static class AsyncOn {
    }

    @Autowired private RequestReportService service;

    @MockitoBean private ReportAccessChecker accessChecker;
    @MockitoBean private ReportSavePort savePort;
    @MockitoBean private ReportReplayPort replayPort;
    // Devolve 0: aqui se mede só a fila do pool, não o teto por pessoa (RequestReportServiceTest).
    @MockitoBean private ReportInProgressPort inProgressPort;
    @MockitoBean private ReportGenerationJob job;

    private final CountDownLatch releaseJobs = new CountDownLatch(1);
    private final AtomicLong ids = new AtomicLong();

    private final GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(2L))
            .type(ReportType.VISIT).build();

    @BeforeEach
    void setUp() {
        when(savePort.save(any())).thenAnswer(call -> {
            Report report = call.getArgument(0);
            return report.getId() != null ? report : report.toBuilder().id(ids.incrementAndGet()).build();
        });
    }

    @AfterEach
    void release() {
        releaseJobs.countDown();
    }

    @Test
    void theRequestReturnsWhileThePdfIsStillBeingBuilt_onTheReportPool() throws Exception {
        CountDownLatch jobStarted = new CountDownLatch(1);
        AtomicReference<String> jobThread = new AtomicReference<>();
        doAnswer(call -> {
            jobThread.set(Thread.currentThread().getName());
            jobStarted.countDown();
            releaseJobs.await(10, TimeUnit.SECONDS);
            return null;
        }).when(job).generate(any());

        long start = System.nanoTime();
        Report report = service.request(request, "ana", "Ana");
        Duration answeredIn = Duration.ofNanos(System.nanoTime() - start);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.GENERATING);
        assertThat(jobStarted.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(releaseJobs.getCount()).as("a montagem ainda está presa quando o pedido já respondeu").isEqualTo(1);
        assertThat(jobThread.get()).startsWith("ReportGen-");
        assertThat(answeredIn).isLessThan(Duration.ofSeconds(2));
        System.out.println("RNF07: pedido respondeu em " + answeredIn.toMillis() + " ms com a montagem ainda em andamento");
    }

    @Test
    void fourRequestsAtOnce_runOnFourThreads_withoutWaitingForTheQueueToFill() throws Exception {
        CountDownLatch running = new CountDownLatch(4);
        doAnswer(call -> {
            running.countDown();
            releaseJobs.await(10, TimeUnit.SECONDS);
            return null;
        }).when(job).generate(any());

        for (int i = 0; i < 4; i++) {
            service.request(request, "ana", "Ana");
        }

        // Com núcleo 2 e máximo 4, o ThreadPoolExecutor só abriria a 3ª thread com a fila de 50 cheia.
        assertThat(running.await(5, TimeUnit.SECONDS)).as("as 4 montagens rodam juntas").isTrue();
    }

    @Test
    void whenThePoolAndItsQueueAreFull_theNextRequestFailsNowAsSystemBusy() {
        doAnswer(call -> {
            releaseJobs.await(10, TimeUnit.SECONDS);
            return null;
        }).when(job).generate(any());

        // 4 threads ocupadas + 50 na fila (ReportAsyncConfig): o 55º pedido não cabe.
        List<Report> answers = new ArrayList<>();
        for (int i = 0; i < 55; i++) {
            answers.add(service.request(request, "ana", "Ana"));
        }

        assertThat(answers.subList(0, 54)).allMatch(report -> report.getStatus() == ReportStatus.GENERATING);
        assertThat(answers.get(54).getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(answers.get(54).getFailureCode()).isEqualTo(ReportFailureCode.SYSTEM_BUSY);
    }
}
