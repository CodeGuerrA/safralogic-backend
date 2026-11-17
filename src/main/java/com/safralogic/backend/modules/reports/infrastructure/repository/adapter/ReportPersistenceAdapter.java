package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.domain.dto.ReportSearchCriteria;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.port.InterruptedReportPort;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportGenerationPort;
import com.safralogic.backend.modules.reports.domain.port.ReportInProgressPort;
import com.safralogic.backend.modules.reports.domain.port.ReportReplayPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;
import com.safralogic.backend.shared.search.LikeSearchPattern;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Delega ao repositório sem envolver a exceção em um tipo próprio: a política de
 * falha do relatório vive em um lugar só — {@code StoreGeneratedReportService},
 * que deixa a falha de gravação PROPAGAR (o job retenta e, esgotadas as tentativas, marca FAILED).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportPersistenceAdapter
        implements ReportSavePort, ReportListPort, ReportFindPort, ReportReplayPort, ReportGenerationPort,
        InterruptedReportPort, ReportInProgressPort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_reports_generated_by_client_request";

    /** Id que nenhuma linha tem (a chave é identidade, a partir de 1): ocupa a lista vazia do IN da busca. */
    private static final Long NO_ID = -1L;

    private final ReportRepository repository;
    private final ReportPersistenceMapper mapper;

    @Override
    public Report save(Report report) {
        log.debug("Persistindo relatório: fieldId={}, type={}", report.getFieldId(), report.getType());
        try {
            return mapper.toDomainEntity(repository.saveAndFlush(mapper.toJpaEntity(report)));
        } catch (DataIntegrityViolationException e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint");
                throw new DuplicateClientRequestException(e);
            }
            throw e;
        }
    }

    @Override
    public Optional<Report> findByOwnerAndClientRequestId(String generatedBy, UUID clientRequestId) {
        return repository.findByGeneratedByAndClientRequestId(generatedBy, clientRequestId)
                .map(mapper::toDomainEntity);
    }

    @Override
    public List<Report> listByOwner(String generatedBy) {
        log.debug("Listando relatórios do usuário");
        return repository.findAllByGeneratedByOrderByCreatedAtDesc(generatedBy).stream()
                .map(mapper::toDomainEntity)
                .toList();
    }

    @Override
    public PageResult<Report> listByOwner(String generatedBy, ReportSearchCriteria criteria, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Listando relatórios do usuário, página {}", pageable.getPageNumber());
        Page<ReportJpaEntity> page = criteria == null || criteria.text() == null || criteria.text().isBlank()
                ? repository.findAllByGeneratedBy(generatedBy, pageable)
                : repository.searchByOwner(generatedBy, LikeSearchPattern.of(criteria.text()),
                        LikeSearchPattern.ACCENTS, LikeSearchPattern.PLAIN, idsOrNone(criteria.fieldIds()),
                        idsOrNone(criteria.cycleIds()), pageable);
        return SpringPages.toResult(page.map(mapper::toDomainEntity));
    }

    private static Collection<Long> idsOrNone(List<Long> ids) {
        return ids == null || ids.isEmpty() ? List.of(NO_ID) : ids;
    }

    @Override
    public Optional<Report> findByIdAndOwner(Long id, String generatedBy) {
        log.debug("Buscando relatório: id={}", id);
        return repository.findByIdAndGeneratedBy(id, generatedBy).map(mapper::toDomainEntity);
    }

    @Override
    public Optional<Report> findById(Long id) {
        return repository.findById(id).map(mapper::toDomainEntity);
    }

    @Override
    public int failGeneratingCreatedBefore(LocalDateTime cutoff) {
        return repository.failStatusCreatedBefore(ReportStatus.GENERATING, ReportStatus.FAILED,
                ReportFailureCode.INTERRUPTED, cutoff, nowDateTime());
    }

    @Override
    public long countGeneratingByOwner(String generatedBy) {
        return repository.countByGeneratedByAndStatus(generatedBy, ReportStatus.GENERATING);
    }
}
