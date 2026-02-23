package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * PERSISTENCE MAPPER: Converte entre o Domínio (regras de negócio) e o Banco de
 * Dados (Tabelas).
 */
@Mapper(componentModel = "spring")
public interface ProducerPersistenceMapper {

    /**
     * Converte uma entidade de domínio para entidade JPA.
     *
     * @param producer entidade de domínio
     * @return entidade JPA
     */
    ProducerJpaEntity toJpaEntity(Producer producer);

    /**
     * Converte uma entidade JPA para entidade de domínio.
     *
     * @param entity entidade JPA
     * @return entidade de domínio
     */
    Producer toDomain(ProducerJpaEntity entity);
}
