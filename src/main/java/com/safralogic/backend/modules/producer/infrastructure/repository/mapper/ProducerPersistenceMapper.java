package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * PERSISTENCE MAPPER: Converte entre o Dominio (regras de negocio) e o Banco de
 * Dados.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE)
public interface ProducerPersistenceMapper {

    /**
     * Converte uma entidade de dominio para entidade JPA.
     * Ignora a lista de fazendas, pois a persistencia e feita separadamente.
     *
     * @param producer entidade de dominio
     * @return entidade JPA
     */
    @Mapping(target = "farms", ignore = true)
    ProducerJpaEntity toJpaEntity(Producer producer);

    /**
     * Converte uma entidade JPA para entidade de dominio.
     *
     * @param entity entidade JPA
     * @return entidade de dominio
     */
    Producer toDomain(ProducerJpaEntity entity);
}
