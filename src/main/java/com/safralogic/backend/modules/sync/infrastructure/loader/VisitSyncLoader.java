package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class VisitSyncLoader implements SyncItemLoader {

    private final VisitRepository repository;
    private final VisitPersistenceMapper persistenceMapper;
    private final VisitApiMapper apiMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.VISIT;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        // Uma consulta traz as visitas com os itens e a biblioteca de cada um (sem N+1).
        List<VisitJpaEntity> rows = repository.fetchDiagnosticItems(List.copyOf(ids));
        return SyncLoaderSupport.byId(rows, VisitJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
