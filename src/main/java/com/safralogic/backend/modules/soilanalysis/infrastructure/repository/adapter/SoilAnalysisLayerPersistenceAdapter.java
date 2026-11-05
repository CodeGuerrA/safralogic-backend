package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerListPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapper;

import com.safralogic.backend.shared.sync.IfMatchPrecondition;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SoilAnalysisLayerPersistenceAdapter implements SoilAnalysisLayerListPort, SoilAnalysisLayerReviewPort {

    private final SoilAnalysisLayerRepository repository;
    private final SoilAnalysisLayerPersistenceMapper mapper;
    private final IfMatchPrecondition ifMatch;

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

    /**
     * PATCH da revisão com If-Match: trava a linha e confere a versão na mesma transação da gravação.
     * saveAndFlush, porque o updated_at só nasce no flush e o ETag da resposta seria o da versão anterior.
     */
    @Override
    @Transactional
    public SoilAnalysisLayer save(SoilAnalysisLayer layer) {
        if (layer.getId() != null) {
            repository.lockById(layer.getId())
                    .ifPresent(current -> ifMatch.verify(current.getCreatedAt(), current.getUpdatedAt()));
        }
        return mapper.toDomainEntity(repository.saveAndFlush(mapper.toJpaEntity(layer)));
    }
}
