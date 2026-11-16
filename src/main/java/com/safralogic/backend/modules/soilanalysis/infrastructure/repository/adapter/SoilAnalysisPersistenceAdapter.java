package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.ExtractionQualityPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisDeletePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.util.BrazilDateTime;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisPersistenceAdapter
        implements SoilAnalysisSavePort, SoilAnalysisFindPort, SoilAnalysisListPort, SoilAnalysisDeletePort,
        ExtractionQualityPort {

    /** Leitura suspeita de uma camada: índices que não batem ou valor fora da faixa. */
    private static final List<ConsistencyStatus> SUSPECT = List.of(ConsistencyStatus.DIVERGENT,
            ConsistencyStatus.OUT_OF_RANGE);

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_soil_analyses_created_by_client_request";

    private final SoilAnalysisRepository repository;
    private final SoilAnalysisPersistenceMapper mapper;
    private final SoilAnalysisLayerRepository layerRepository;
    private final SyncDeletionRecorder syncDeletions;

    @Override
    public SoilAnalysis save(SoilAnalysis soilAnalysis) {
        log.debug("Persistindo análise de solo: fieldId={}", soilAnalysis.getFieldId());
        try {
            return mapper.toDomainEntity(repository.saveAndFlush(mapper.toJpaEntity(soilAnalysis)));
        } catch (Exception e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: createdBy={}", soilAnalysis.getCreatedBy());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar análise de solo: {}", e.getMessage(), e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_UPLOAD_FAILED,
                    "Erro ao salvar análise de solo", e);
        }
    }

    @Override
    @Transactional
    public boolean claimForExtraction(Long soilAnalysisId) {
        return repository.updateStatusUnlessAlready(soilAnalysisId, ExtractionStatus.PENDING,
                BrazilDateTime.nowDateTime()) == 1;
    }

    @Override
    public Optional<SoilAnalysis> findByObjectKey(String objectKey) {
        try {
            return repository.findFirstByObjectKey(objectKey).map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro ao buscar análise de solo pela chave do PDF", e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_READ_FAILED,
                    "Erro ao buscar análise de solo pela chave do PDF", e);
        }
    }

    @Override
    public Optional<SoilAnalysis> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId) {
        try {
            return repository.findByCreatedByAndClientRequestId(createdBy, clientRequestId)
                    .map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro ao buscar análise de solo por clientRequestId", e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_READ_FAILED,
                    "Erro ao buscar análise de solo por identificador de envio", e);
        }
    }

    @Override
    public Optional<SoilAnalysis> findById(Long id) {
        log.debug("Buscando análise de solo: id={}", id);
        try {
            return repository.findById(id).map(mapper::toDomainEntity);
        } catch (Exception e) {
            log.error("Erro ao buscar análise de solo: id={}", id, e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_READ_FAILED,
                    "Erro ao buscar análise de solo: id=" + id, e);
        }
    }

    @Override
    public PageResult<SoilAnalysis> listByCycle(Long cycleId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Listando análises de solo por ciclo: cycleId={}", cycleId);
        try {
            return SpringPages.toResult(repository.findAllByCycleId(cycleId, pageable).map(mapper::toDomainEntity));
        } catch (Exception e) {
            log.error("Erro ao listar análises de solo por ciclo: cycleId={}", cycleId, e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_READ_FAILED,
                    "Erro ao listar análises de solo por ciclo: cycleId=" + cycleId, e);
        }
    }

    @Override
    public PageResult<SoilAnalysis> listByCycleOrLinkedField(Long cycleId, Long fieldId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        return SpringPages.toResult(
                repository.findAllByCycleIdOrLinkedFieldId(cycleId, fieldId, pageable).map(mapper::toDomainEntity));
    }

    @Override
    public List<SoilAnalysis> listByCycle(Long cycleId) {
        log.debug("Listando todas as análises de solo por ciclo (List): cycleId={}", cycleId);
        try {
            return repository.findAllByCycleId(cycleId).stream()
                    .map(mapper::toDomainEntity)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Erro ao listar análises de solo por ciclo (List): cycleId={}", cycleId, e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_READ_FAILED,
                    "Erro ao listar análises de solo por ciclo: cycleId=" + cycleId, e);
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        log.debug("Deletando análise de solo do banco: id={}", id);
        try {
            // Lápides antes da exclusão, na mesma transação: o laudo e as camadas dele saem do app. Com o laudo apagado o feed não entrega mais as camadas dele.
            syncDeletions.recordDeleted(SyncEntity.SOIL_ANALYSIS_LAYER, layerRepository.findIdsBySoilAnalysisId(id));
            syncDeletions.recordDeleted(SyncEntity.SOIL_ANALYSIS, List.of(id));
            // As camadas saem na mesma transação: não há chave estrangeira e elas ficariam órfãs no banco.
            layerRepository.deleteAllBySoilAnalysisId(id);
            repository.deleteById(id);
            // Sem o flush a falha só apareceria no commit, fora deste try, e perderia o erro de negócio de antes.
            repository.flush();
        } catch (Exception e) {
            log.error("Erro ao deletar análise de solo: id={}", id, e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_DELETE_FAILED,
                    "Erro ao deletar análise de solo: id=" + id, e);
        }
    }

    @Override
    public List<Boolean> recentDivergence(String labName, int limit) {
        if (labName == null || labName.isBlank()) {
            return List.of();
        }
        return repository.findRecentLayerStatusMatches(labName, ExtractionStatus.EXTRACTED, SUSPECT,
                PageRequest.of(0, limit));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, LocalDate> latestReportDateByField() {
        List<ExtractionStatus> readable = List.of(ExtractionStatus.EXTRACTED, ExtractionStatus.REVIEWED);
        return latestDates(repository.latestCreatedAtByField(readable), repository.latestCreatedAtByLinkedField(readable));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, LocalDate> latestReportDateByField(java.util.Collection<Long> fieldIds) {
        if (fieldIds.isEmpty()) {
            return Map.of();
        }
        List<ExtractionStatus> readable = List.of(ExtractionStatus.EXTRACTED, ExtractionStatus.REVIEWED);
        return latestDates(repository.latestCreatedAtByFieldIn(readable, fieldIds),
                repository.latestCreatedAtByLinkedFieldIn(readable, fieldIds));
    }

    private Map<Long, LocalDate> latestDates(List<Object[]> own, List<Object[]> linked) {
        Map<Long, LocalDate> latest = new HashMap<>();
        Stream.concat(own.stream(), linked.stream())
                .forEach(row -> latest.merge((Long) row[0], ((LocalDateTime) row[1]).toLocalDate(),
                        (a, b) -> a.isAfter(b) ? a : b));
        return latest;
    }
}
