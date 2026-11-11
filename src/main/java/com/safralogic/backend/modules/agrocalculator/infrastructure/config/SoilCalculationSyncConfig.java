package com.safralogic.backend.modules.agrocalculator.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilCalculationResponse;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity.SoilCalculationJpaEntity;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapper;
import com.safralogic.backend.modules.sync.application.facade.SyncLoader;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Entrega ao sync o que este módulo sincroniza. O loader reaproveita o repositório e os mapeadores daqui,
 * para o item ser byte a byte o DTO que a rota do módulo devolve. A posse não é decidida aqui: o feed do
 * sync já filtrou os ids pelo dono.
 */
@Configuration
public class SoilCalculationSyncConfig {

    @Bean
    SyncItemLoader soilCalculationSyncLoader(SoilCalculationRepository repository, SoilCalculationPersistenceMapper persistenceMapper) {
        return new SyncLoader<>(SyncEntity.SOIL_CALCULATION, repository::findAllById, SoilCalculationJpaEntity::getId,
                row -> SoilCalculationResponse.from(persistenceMapper.toDomainEntity(row)));
    }
}
