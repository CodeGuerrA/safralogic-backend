package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.application.service.ReportAccessChecker;
import com.safralogic.backend.modules.reports.application.service.RequestReportService;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.ClientRequestConflictException;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.SyncTestSupport;

/**
 * Relatório pedido pelo app: a constraint barra o reenvio, a busca é do dono e a corrida perdida devolve o vencedor.
 * Também a situação no banco: linha antiga entra READY, a troca grava updated_at e o preso em geração vira INTERRUPTED.
 */
@DataJpaTest
@Import({ ReportPersistenceAdapter.class, ReportPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReportClientRequestIdTest {

    private final UUID key = UUID.randomUUID();
    private final AtomicInteger sequence = new AtomicInteger();

    @Autowired private ReportPersistenceAdapter adapter;
    @Autowired private ReportRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Report report(String owner, Long fieldId, UUID requestId) {
        return Report.builder().farmId(1L).fieldId(fieldId).type(ReportType.values()[0]).fileName("r.pdf")
                .objectKey("key-" + sequence.incrementAndGet() + "-" + UUID.randomUUID()).generatedBy(owner)
                .clientRequestId(requestId).build();
    }

    private GenerateReportDomainRequest request(Long fieldId, UUID requestId) {
        return GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(fieldId)).type(ReportType.values()[0])
                .clientRequestId(requestId).build();
    }

    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

    private RequestReportService service() {
        return new RequestReportService(mock(ReportAccessChecker.class), adapter, adapter, adapter, publisher);
    }

    @Test
    void findsTheReportOnlyForTheUserThatGeneratedIt() {
        adapter.save(report("ana", 2L, key));

        assertThat(adapter.findByOwnerAndClientRequestId("ana", key)).isPresent();
        assertThat(adapter.findByOwnerAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        adapter.save(report("ana", 2L, key));

        assertThatThrownBy(() -> adapter.save(report("ana", 2L, key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        adapter.save(report("bruno", 2L, key));
        adapter.save(report("ana", 2L, null));
        adapter.save(report("ana", 2L, null));

        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    void theReplayReturnsTheExistingRequest_withoutAnotherOne_andAnotherFieldIs409() {
        Report first = service().request(request(2L, key), "ana", "Ana");

        Report replay = service().request(request(2L, key), "ana", "Ana");

        assertThat(replay.getId()).isEqualTo(first.getId());
        assertThat(replay.getStatus()).isEqualTo(ReportStatus.GENERATING);
        assertThat(repository.count()).isEqualTo(1);
        verify(publisher, times(1)).publishEvent(any(Object.class));
        assertThatThrownBy(() -> service().request(request(3L, key), "ana", "Ana"))
                .isInstanceOf(ClientRequestConflictException.class);
    }

    @Test
    void requestingTheSameKeyConcurrently_leavesOneReportAndNeverFails() throws Exception {
        RequestReportService service = service();
        GenerateReportDomainRequest request = request(2L, key);

        List<Report> results = SyncTestSupport.sendConcurrently(240, () -> service.request(request, "ana", "Ana"));

        assertThat(results.stream().map(Report::getId).distinct()).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void reportsOfBeforeThisChange_areReady_andOnlyOldGeneratingOnesAreMarkedInterrupted() {
        Report archived = adapter.save(report("ana", 2L, null));
        Report stuck = adapter.save(report("ana", 2L, null).toBuilder().status(ReportStatus.GENERATING).build());

        assertThat(archived.getStatus()).isEqualTo(ReportStatus.READY);
        assertThat(adapter.failGeneratingCreatedBefore(LocalDateTime.now().minusYears(1))).isZero();
        assertThat(adapter.failGeneratingCreatedBefore(LocalDateTime.now().plusYears(1))).isEqualTo(1);

        Report interrupted = adapter.findById(stuck.getId()).orElseThrow();
        assertThat(interrupted.getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(interrupted.getFailureCode()).isEqualTo(ReportFailureCode.INTERRUPTED);
        assertThat(repository.findById(stuck.getId()).orElseThrow().getUpdatedAt()).isNotNull();
        assertThat(adapter.findById(archived.getId()).orElseThrow().getStatus()).isEqualTo(ReportStatus.READY);
    }

    @Test
    void changingTheStatus_stampsUpdatedAt_forTheSyncFeed() {
        Report pending = adapter.save(report("ana", 2L, null).toBuilder().status(ReportStatus.GENERATING).build());
        assertThat(repository.findById(pending.getId()).orElseThrow().getUpdatedAt()).isNull();

        adapter.save(pending.markReady());

        assertThat(repository.findById(pending.getId()).orElseThrow().getUpdatedAt()).isNotNull();
        assertThat(repository.findById(pending.getId()).orElseThrow().getCreatedAt()).isNotNull();
    }

    @Test
    void countsOnlyTheOwnersReportsStillGenerating() {
        adapter.save(report("ana", 2L, null).toBuilder().status(ReportStatus.GENERATING).build());
        adapter.save(report("ana", 2L, null).toBuilder().status(ReportStatus.GENERATING).build());
        adapter.save(report("ana", 2L, null).toBuilder().status(ReportStatus.READY).build());
        adapter.save(report("ana", 2L, null).toBuilder().status(ReportStatus.FAILED)
                .failureCode(ReportFailureCode.SYSTEM_BUSY).build());
        adapter.save(report("bruno", 2L, null).toBuilder().status(ReportStatus.GENERATING).build());

        assertThat(adapter.countGeneratingByOwner("ana")).isEqualTo(2);
        assertThat(adapter.countGeneratingByOwner("carla")).isZero();
    }
}
