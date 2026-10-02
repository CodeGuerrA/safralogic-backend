package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationDeletePort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationFindPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationListPort;
import com.safralogic.backend.modules.agrocalculator.domain.port.SoilCalculationSavePort;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoilCalculationPersistenceAdapter implements SoilCalculationSavePort, SoilCalculationListPort,
        SoilCalculationFindPort, SoilCalculationDeletePort {

    private final SoilCalculationRepository repository;
    private final SoilCalculationPersistenceMapper mapper;

    @Override
    public SoilCalculation save(SoilCalculation calculation) {
        log.debug("Persistindo cálculo agronômico: fieldId={}, método={}",
                calculation.getFieldId(), calculation.getMethod());
        try {
            return mapper.toDomainEntity(repository.save(mapper.toJpaEntity(calculation)));
        } catch (Exception e) {
            log.error("Erro ao salvar cálculo agronômico: fieldId={}", calculation.getFieldId(), e);
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.SOIL_CALCULATION_SAVE_FAILED,
                    "Erro ao salvar cálculo agronômico");
        }
    }

    @Override
    public Page<SoilCalculation> listByField(Long fieldId, Pageable pageable) {
        return repository.findAllByFieldIdOrderByCreatedAtDesc(fieldId, pageable).map(mapper::toDomainEntity);
    }

    @Override
    public List<SoilCalculation> listAllByField(Long fieldId) {
        return repository.findAllByFieldIdOrderByCreatedAtDescIdDesc(fieldId).stream()
                .map(mapper::toDomainEntity)
                .toList();
    }

    @Override
    public Optional<SoilCalculation> findById(Long id) {
        return repository.findById(id).map(mapper::toDomainEntity);
    }

    @Override
    public void delete(Long id) {
        repository.deleteById(id);
    }

    @Override
    public void deleteGeneratedAutomatically(Long soilAnalysisId) {
        long removed = repository.deleteBySoilAnalysisIdAndGeneratedAutomaticallyTrue(soilAnalysisId);
        log.debug("Cálculos automáticos trocados: soilAnalysisId={}, removidos={}", soilAnalysisId, removed);
    }
}
