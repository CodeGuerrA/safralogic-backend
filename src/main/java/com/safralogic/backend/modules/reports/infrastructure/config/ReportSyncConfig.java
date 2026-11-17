package com.safralogic.backend.modules.reports.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.reports.api.dto.ReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.ReportView;
import com.safralogic.backend.modules.reports.infrastructure.repository.ReportRepository;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class ReportSyncConfig {

    @Bean
    SyncItemLoader reportSyncLoader(ReportRepository repository, ReportPersistenceMapper persistenceMapper) {
        return new SyncLoader<>(SyncEntity.REPORT, repository::findAllById, ReportJpaEntity::getId,
                row -> ReportResponseDTO.from(ReportView.from(persistenceMapper.toDomainEntity(row))));
    }
}
