package com.safralogic.backend.modules.reports.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapper;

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

    private final ReportRepository repository;
    private final ReportPersistenceMapper mapper;

    @Override
    public Report save(Report report) {
        log.debug("Persistindo relatório: fieldId={}, type={}", report.getFieldId(), report.getType());
        return mapper.toDomainEntity(repository.save(mapper.toJpaEntity(report)));
    }

    @Override
    public List<Report> listByOwner(String generatedBy) {
        log.debug("Listando relatórios do usuário");
        return repository.findAllByGeneratedByOrderByCreatedAtDesc(generatedBy).stream()
                .map(mapper::toDomainEntity)
                .toList();
    }

    @Override
    public Optional<Report> findByIdAndOwner(Long id, String generatedBy) {
        log.debug("Buscando relatório: id={}", id);
        return repository.findByIdAndGeneratedBy(id, generatedBy).map(mapper::toDomainEntity);
    }
}
