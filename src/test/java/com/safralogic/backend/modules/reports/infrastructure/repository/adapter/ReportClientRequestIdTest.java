package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.application.service.StoreGeneratedReportService;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapperImpl;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.shared.sync.ClientRequestConflictException;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.SyncTestSupport;

/** Relatório pedido pelo app: a constraint barra o reenvio, a busca é do dono e a corrida perdida devolve o vencedor. */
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

    private ReportRequestDTO request(Long fieldId, UUID requestId) {
        return ReportRequestDTO.builder().farmId(1L).fieldIds(List.of(fieldId)).type(ReportType.values()[0])
                .clientRequestId(requestId).build();
    }

    private StoreGeneratedReportService service() {
        return new StoreGeneratedReportService(mock(StorageUploadPort.class), adapter, adapter);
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
    void theReplayIsFoundBeforeAnyPdfIsBuilt_andAnotherFieldIs409() {
        adapter.save(report("ana", 2L, key));

        assertThat(service().findReplay(request(2L, key), "ana")).isPresent();
        assertThat(service().findReplay(request(2L, key), "bruno")).isEmpty();
        assertThat(service().findReplay(request(2L, null), "ana")).isEmpty();
        assertThatThrownBy(() -> service().findReplay(request(3L, key), "ana"))
                .isInstanceOf(ClientRequestConflictException.class);
    }

    @Test
    void archivingTheSameKeyConcurrently_leavesOneReportAndNeverFails() throws Exception {
        StoreGeneratedReportService service = service();
        ReportRequestDTO request = request(2L, key);

        List<Report> results = SyncTestSupport.sendConcurrently(240,
                () -> service.archive(request, new byte[] { 1 }, "relatorio.pdf", "ana", "Ana"));

        assertThat(results.stream().map(Report::getId).distinct()).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }
}
