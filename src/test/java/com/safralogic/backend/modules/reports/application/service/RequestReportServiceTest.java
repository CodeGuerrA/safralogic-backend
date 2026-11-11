package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskRejectedException;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.application.exception.ReportsInProgressLimitException;
import com.safralogic.backend.modules.reports.application.event.ReportRequestedEvent;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.domain.port.ReportInProgressPort;
import com.safralogic.backend.modules.reports.domain.port.ReportReplayPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;

/** O pedido responde sem montar o PDF: confere o acesso, grava GENERATING e entrega o trabalho ao evento. */
class RequestReportServiceTest {

    private final ReportAccessChecker accessChecker = mock(ReportAccessChecker.class);
    private final ReportSavePort savePort = mock(ReportSavePort.class);
    private final ReportReplayPort replayPort = mock(ReportReplayPort.class);
    private final ReportInProgressPort inProgressPort = mock(ReportInProgressPort.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final RequestReportService service = new RequestReportService(accessChecker, savePort, replayPort,
            inProgressPort, publisher);
    private final AtomicLong ids = new AtomicLong(40);

    private final GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(2L, 3L))
            .type(ReportType.VISIT).build();

    @BeforeEach
    void saveAssignsIds() {
        when(savePort.save(any())).thenAnswer(call -> {
            Report report = call.getArgument(0);
            return report.getId() != null ? report : report.toBuilder().id(ids.incrementAndGet()).build();
        });
    }

    @Test
    void savesTheRequestAsGenerating_andHandsTheWholeRequestToTheEvent() throws Exception {
        Report report = service.request(request, "ana", "Ana");

        assertThat(report.getStatus()).isEqualTo(ReportStatus.GENERATING);
        assertThat(report.getObjectKey()).contains("relatorio-visit-").endsWith(".pdf");
        assertThat(report.getGeneratedBy()).isEqualTo("ana");
        ArgumentCaptor<ReportRequestedEvent> event = ArgumentCaptor.forClass(ReportRequestedEvent.class);
        verify(publisher).publishEvent(event.capture());
        assertThat(event.getValue().reportId()).isEqualTo(report.getId());
        assertThat(event.getValue().request().getFieldIds()).containsExactly(2L, 3L);
        verify(accessChecker).check(request, "ana");
    }

    @Test
    void accessDenied_isAnsweredNow_andNothingIsSaved() {
        doThrow(new IllegalArgumentException("Talhão informado não pertence à fazenda."))
                .when(accessChecker).check(request, "ana");

        assertThatThrownBy(() -> service.request(request, "ana", "Ana")).isInstanceOf(IllegalArgumentException.class);
        verify(savePort, never()).save(any());
        verify(publisher, never()).publishEvent(any());
    }

    @Test
    void fullQueue_marksTheRequestFailed_insteadOfLeavingItGeneratingForever() {
        doThrow(new TaskRejectedException("fila cheia")).when(publisher).publishEvent(any(Object.class));

        Report report = service.request(request, "ana", "Ana");

        assertThat(report.getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(report.getFailureCode()).isEqualTo(ReportFailureCode.SYSTEM_BUSY);
    }

    @Test
    void ownerWithThreeReportsGenerating_isRefusedWith429_beforeCheckingAccessOrSaving() {
        when(inProgressPort.countGeneratingByOwner("ana")).thenReturn(3L);

        assertThatThrownBy(() -> service.request(request, "ana", "Ana"))
                .isInstanceOfSatisfying(ReportsInProgressLimitException.class, refused -> {
                    assertThat(refused.getHttpStatus().value()).isEqualTo(429);
                    assertThat(refused.getPublicCode()).isEqualTo("REPORTS_IN_PROGRESS_LIMIT");
                });
        verify(accessChecker, never()).check(any(), any());
        verify(savePort, never()).save(any());
        verify(publisher, never()).publishEvent(any());
    }

    @Test
    void ownerWithTwoReportsGenerating_mayStillAskForAThird() {
        when(inProgressPort.countGeneratingByOwner("ana")).thenReturn(2L);

        assertThat(service.request(request, "ana", "Ana").getStatus()).isEqualTo(ReportStatus.GENERATING);
    }

    @Test
    void resendOfARequestAlreadyMade_isAnsweredEvenAtTheLimit_becauseItCreatesNothing() {
        UUID key = UUID.randomUUID();
        GenerateReportDomainRequest resend = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(2L)).type(ReportType.VISIT)
                .clientRequestId(key).build();
        Report existing = Report.builder().id(7L).fieldId(2L).generatedBy("ana").status(ReportStatus.GENERATING)
                .build();
        when(replayPort.findByOwnerAndClientRequestId("ana", key)).thenReturn(Optional.of(existing));
        when(inProgressPort.countGeneratingByOwner("ana")).thenReturn(3L);

        assertThat(service.request(resend, "ana", "Ana").getId()).isEqualTo(7L);
        verify(publisher, never()).publishEvent(any());
    }

    @Test
    void tenSimultaneousRequestsFromTheSamePerson_createExactlyThree() throws Exception {
        // A gravação demora: sem a trava por pessoa, os 10 contam 0 antes de qualquer um gravar.
        AtomicInteger generating = new AtomicInteger();
        when(inProgressPort.countGeneratingByOwner("ana")).thenAnswer(call -> (long) generating.get());
        doAnswer(call -> {
            Thread.sleep(20);
            generating.incrementAndGet();
            Report report = call.getArgument(0);
            return report.toBuilder().id(ids.incrementAndGet()).build();
        }).when(savePort).save(any());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<Report>> answers = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            answers.add(pool.submit(() -> {
                start.await();
                return service.request(request, "ana", "Ana");
            }));
        }

        start.countDown();
        int created = 0;
        int refused = 0;
        for (Future<Report> answer : answers) {
            try {
                answer.get(10, TimeUnit.SECONDS);
                created++;
            } catch (ExecutionException failure) {
                assertThat(failure.getCause()).isInstanceOf(ReportsInProgressLimitException.class);
                refused++;
            }
        }
        pool.shutdownNow();

        assertThat(created).isEqualTo(3);
        assertThat(refused).isEqualTo(7);
    }
}
