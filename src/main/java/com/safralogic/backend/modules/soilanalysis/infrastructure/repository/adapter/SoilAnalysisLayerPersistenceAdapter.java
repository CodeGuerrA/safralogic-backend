package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerListPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapper;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SoilAnalysisLayerPersistenceAdapter implements SoilAnalysisLayerListPort, SoilAnalysisLayerReviewPort {

    private final SoilAnalysisLayerRepository repository;
    private final SoilAnalysisLayerPersistenceMapper mapper;

    /** Uma consulta só traz todas as camadas da análise — sem N+1. */
    @Override
    public List<SoilAnalysisLayer> listBySoilAnalysisId(Long soilAnalysisId) {
        return repository.findAllBySoilAnalysisId(soilAnalysisId).stream()
                .map(mapper::toDomainEntity)
                .toList();
    }

    @Override
    public Optional<SoilAnalysisLayer> findById(Long layerId) {
        return repository.findById(layerId).map(mapper::toDomainEntity);
    }

    @Override
    public SoilAnalysisLayer save(SoilAnalysisLayer layer) {
        return mapper.toDomainEntity(repository.save(mapper.toJpaEntity(layer)));
    }
}
