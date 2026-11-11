package com.safralogic.backend.modules.agrilibrary.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.agrilibrary.api.mapper.AgriculturalLibraryMapper;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class AgriculturalLibrarySyncConfig {

    @Bean
    SyncItemLoader librarySyncLoader(AgriculturalLibraryRepository repository, AgriculturalLibraryPersistenceMapper persistenceMapper, AgriculturalLibraryMapper apiMapper) {
        return new SyncLoader<>(SyncEntity.LIBRARY, repository::findAllById, AgriculturalLibraryJpaEntity::getId,
                row -> apiMapper.toResponse(persistenceMapper.toDomainEntity(row)));
    }
}
