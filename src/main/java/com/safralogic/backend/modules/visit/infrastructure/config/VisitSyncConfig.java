package com.safralogic.backend.modules.visit.infrastructure.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitLibraryNameEnricher;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class VisitSyncConfig {

    @Bean
    SyncItemLoader visitSyncLoader(VisitRepository repository, VisitPersistenceMapper persistenceMapper, VisitApiMapper apiMapper,
            VisitLibraryNameEnricher libraryNames) {
        // Uma consulta à biblioteca por página do feed, não uma por visita.
        return SyncLoader.batched(SyncEntity.VISIT, ids -> repository.fetchDiagnosticItems(List.copyOf(ids)), VisitJpaEntity::getId,
                rows -> {
                    List<Visit> visits = rows.stream().map(persistenceMapper::toDomainEntity).toList();
                    libraryNames.enrichAll(visits);
                    return visits.stream().<Object>map(apiMapper::toResponse).toList();
                });
    }
}
