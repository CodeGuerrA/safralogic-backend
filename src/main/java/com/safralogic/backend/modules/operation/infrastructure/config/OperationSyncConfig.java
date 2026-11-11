package com.safralogic.backend.modules.operation.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapper;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class OperationSyncConfig {

    @Bean
    SyncItemLoader operationSyncLoader(OperationRepository repository, OperationPersistenceMapper persistenceMapper, OperationApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.OPERATION, repository::findAllById, OperationJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomain(row)));
    }
}
