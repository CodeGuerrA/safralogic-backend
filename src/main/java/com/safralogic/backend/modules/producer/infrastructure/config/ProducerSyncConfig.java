package com.safralogic.backend.modules.producer.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.producer.api.mapper.ProducerApiMapper;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class ProducerSyncConfig {

    @Bean
    SyncItemLoader producerSyncLoader(ProducerRepository repository, ProducerPersistenceMapper persistenceMapper, ProducerApiMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.PRODUCER, repository::findAllById, ProducerJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomain(row)));
    }
}
