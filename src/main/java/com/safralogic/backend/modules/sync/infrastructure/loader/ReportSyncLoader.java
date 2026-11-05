package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.reports.api.dto.ReportResponseDTO;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapper;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ReportSyncLoader implements SyncItemLoader {

    private final ReportRepository repository;
    private final ReportPersistenceMapper persistenceMapper;

    @Override
    public SyncEntity entity() {
        return SyncEntity.REPORT;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        return SyncLoaderSupport.byId(repository.findAllById(ids), ReportJpaEntity::getId,
                row -> ReportResponseDTO.from(persistenceMapper.toDomainEntity(row)));
    }
}
