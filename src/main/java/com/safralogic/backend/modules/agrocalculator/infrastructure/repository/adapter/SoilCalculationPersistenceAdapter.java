package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.adapter;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationListPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationSavePort;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoilCalculationPersistenceAdapter implements SoilCalculationSavePort, SoilCalculationListPort,
        SoilCalculationFindPort, SoilCalculationDeletePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_soil_calculations_created_by_client_request";

    private final SoilCalculationRepository repository;
    private final SoilCalculationPersistenceMapper mapper;
    private final SyncDeletionRecorder syncDeletions;

    @Override
    public SoilCalculation save(SoilCalculation calculation) {
        log.debug("Persistindo cálculo agronômico: fieldId={}, método={}",
                calculation.getFieldId(), calculation.getMethod());
        try {
            return mapper.toDomainEntity(repository.saveAndFlush(mapper.toJpaEntity(calculation)));
        } catch (Exception e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: createdBy={}", calculation.getCreatedBy());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar cálculo agronômico: fieldId={}", calculation.getFieldId(), e);
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.SOIL_CALCULATION_SAVE_FAILED,
                    "Erro ao salvar cálculo agronômico");
        }
    }

    @Override
    public PageResult<SoilCalculation> listByField(Long fieldId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        return SpringPages.toResult(
                repository.findAllByFieldIdOrderByCreatedAtDesc(fieldId, pageable).map(mapper::toDomainEntity));
    }

    @Override
    public List<SoilCalculation> listAllByField(Long fieldId) {
        return repository.findAllByFieldIdOrderByCreatedAtDescIdDesc(fieldId).stream()
                .map(mapper::toDomainEntity)
                .toList();
    }

    @Override
    public Optional<SoilCalculation> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId) {
        return repository.findByCreatedByAndClientRequestId(createdBy, clientRequestId).map(mapper::toDomainEntity);
    }

    @Override
    public Optional<SoilCalculation> findById(Long id) {
        return repository.findById(id).map(mapper::toDomainEntity);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // Exclusão definitiva: o app só sabe que o id sumiu se a lápide sair antes, na mesma transação.
        syncDeletions.recordDeleted(SyncEntity.SOIL_CALCULATION, List.of(id));
        repository.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteGeneratedAutomatically(Long soilAnalysisId) {
        syncDeletions.recordDeleted(SyncEntity.SOIL_CALCULATION, repository.findGeneratedAutomaticallyIds(soilAnalysisId));
        long removed = repository.deleteBySoilAnalysisIdAndGeneratedAutomaticallyTrue(soilAnalysisId);
        log.debug("Cálculos automáticos trocados: soilAnalysisId={}, removidos={}", soilAnalysisId, removed);
    }
}
