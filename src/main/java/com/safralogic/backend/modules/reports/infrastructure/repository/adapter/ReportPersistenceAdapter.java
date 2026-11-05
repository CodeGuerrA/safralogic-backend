package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapper;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Delega ao repositório sem envolver a exceção em um tipo próprio: a política de
 * falha do relatório vive em um lugar só — {@code StoreGeneratedReportService},
 * que decide que perder o histórico não pode custar o PDF ao usuário.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportPersistenceAdapter implements ReportSavePort, ReportListPort, ReportFindPort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_reports_generated_by_client_request";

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
    public Page<Report> listByOwner(String generatedBy, Pageable pageable) {
        log.debug("Listando relatórios do usuário, página {}", pageable.getPageNumber());
        return repository.findAllByGeneratedBy(generatedBy, pageable).map(mapper::toDomainEntity);
    }

    @Override
    public Optional<Report> findByIdAndOwner(Long id, String generatedBy) {
        log.debug("Buscando relatório: id={}", id);
        return repository.findByIdAndGeneratedBy(id, generatedBy).map(mapper::toDomainEntity);
    }
}
