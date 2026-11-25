package com.safralogic.backend.modules.farm.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapper;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class FarmSyncConfig {

    @Bean
    SyncItemLoader farmSyncLoader(FarmRepository repository, FarmPersistenceMapper persistenceMapper, FarmApiMapper apiMapper,
            FarmFieldCountEnricher fieldCounts) {
        // Conversão em lote: a contagem de talhões vem do outro módulo em uma consulta por página do feed.
        return SyncLoader.batched(SyncEntity.FARM, repository::findAllById, FarmJpaEntity::getId,
                rows -> fieldCounts.enrichAll(rows.stream().map(persistenceMapper::toDomain).toList()).stream()
                        .<Object>map(apiMapper::toResponse).toList());
    }
}
